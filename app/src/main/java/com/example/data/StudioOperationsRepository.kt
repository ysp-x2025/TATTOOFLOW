package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioOperationsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun studioDoc(studioId: String) = db.collection("studios").document(studioId)

    private fun logError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Real-Time Collection Streams (all aligned with memberUids rules) ---

    fun observeArtists(studioId: String): Flow<List<Artist>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/artists"
        emitAll(
            studioDoc(studioId).collection("artists")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Artist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeCustomers(studioId: String): Flow<List<Customer>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/customers"
        emitAll(
            studioDoc(studioId).collection("customers")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeBookings(studioId: String): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/bookings"
        emitAll(
            studioDoc(studioId).collection("bookings")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.startEpochMillis }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observePayments(studioId: String): Flow<List<Payment>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/payments"
        emitAll(
            studioDoc(studioId).collection("payments")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Payment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.recordedEpochMillis }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeExpenses(studioId: String): Flow<List<Expense>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/expenses"
        emitAll(
            studioDoc(studioId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.expenseEpochMillis }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeDesigns(studioId: String): Flow<List<Design>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/designs"
        emitAll(
            studioDoc(studioId).collection("designs")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Design::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeInventoryItems(studioId: String): Flow<List<InventoryItem>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/inventory_items"
        emitAll(
            studioDoc(studioId).collection("inventory_items")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    fun observeInventoryTransactions(studioId: String): Flow<List<InventoryTransaction>> = flow {
        val uid = requireUserId()
        val path = "studios/$studioId/inventory_transactions"
        emitAll(
            studioDoc(studioId).collection("inventory_transactions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InventoryTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(50)
                }
                .catch { e -> logError(e, OperationType.LIST, path, uid); throw e }
        )
    }

    // --- Mutations returning Result ---

    suspend fun saveArtist(
        studio: Studio,
        actorName: String,
        artistId: String?,
        name: String,
        specialization: String,
        commissionPercent: Double,
        workDays: String,
        workHours: String,
        bio: String?,
        phone: String?,
        available: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = artistId.isNullOrBlank()
        val ref = if (isNew) studioDoc(studio.id).collection("artists").document()
        else studioDoc(studio.id).collection("artists").document(artistId)
        return try {
            val cleanName = name.trim().take(80)
            val cleanSpec = specialization.trim().take(100)
            require(cleanName.isNotEmpty() && cleanSpec.isNotEmpty())
            val batch = db.batch()
            if (isNew) {
                batch.set(
                    ref,
                    filterNonNull(
                        mapOf(
                            "studioId" to studio.id,
                            "memberUids" to studio.memberUids,
                            "createdBy" to uid,
                            "name" to cleanName,
                            "specialization" to cleanSpec,
                            "commissionPercent" to commissionPercent.coerceIn(0.0, 100.0),
                            "workDays" to workDays.trim().ifEmpty { "Tue–Sat" }.take(60),
                            "workHours" to workHours.trim().ifEmpty { "11:00–20:00" }.take(60),
                            "bio" to bio.nullIfBlank()?.take(500),
                            "phone" to phone.nullIfBlank()?.take(40),
                            "available" to available,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "specialization" to cleanSpec,
                    "commissionPercent" to commissionPercent.coerceIn(0.0, 100.0),
                    "workDays" to workDays.trim().ifEmpty { "Tue–Sat" }.take(60),
                    "workHours" to workHours.trim().ifEmpty { "11:00–20:00" }.take(60),
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                bio.nullIfBlank()?.take(500)?.let { updates["bio"] = it }
                phone.nullIfBlank()?.take(40)?.let { updates["phone"] = it }
                batch.update(ref, updates)
            }
            appendActivity(batch, studio, uid, actorName, if (isNew) "ARTIST_ADDED" else "ARTIST_UPDATED", "$cleanName ($cleanSpec)", "artist", ref.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleArtistAvailability(studio: Studio, artist: Artist): Result<Unit> {
        val path = "studios/${studio.id}/artists/${artist.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "available" to !artist.available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomer(
        studio: Studio,
        actorName: String,
        customerId: String?,
        name: String,
        phone: String,
        email: String?,
        dateOfBirth: String?,
        notes: String?,
        referenceImageUris: List<String>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = customerId.isNullOrBlank()
        val ref = if (isNew) studioDoc(studio.id).collection("customers").document()
        else studioDoc(studio.id).collection("customers").document(customerId)
        return try {
            val cleanName = name.trim().take(80)
            val cleanPhone = phone.trim().take(40)
            require(cleanName.isNotEmpty() && cleanPhone.isNotEmpty())
            val boundedRefs = referenceImageUris.map { it.take(500) }.take(10)
            val batch = db.batch()
            if (isNew) {
                batch.set(
                    ref,
                    filterNonNull(
                        mapOf(
                            "studioId" to studio.id,
                            "memberUids" to studio.memberUids,
                            "createdBy" to uid,
                            "name" to cleanName,
                            "phone" to cleanPhone,
                            "email" to email.nullIfBlank()?.take(120),
                            "dateOfBirth" to dateOfBirth.nullIfBlank()?.take(30),
                            "notes" to notes.nullIfBlank()?.take(1000),
                            "referenceImageUris" to boundedRefs,
                            "totalSpent" to 0.0,
                            "visitCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "referenceImageUris" to boundedRefs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                email.nullIfBlank()?.take(120)?.let { updates["email"] = it }
                dateOfBirth.nullIfBlank()?.take(30)?.let { updates["dateOfBirth"] = it }
                notes.nullIfBlank()?.take(1000)?.let { updates["notes"] = it }
                batch.update(ref, updates)
            }
            appendActivity(batch, studio, uid, actorName, if (isNew) "CLIENT_ADDED" else "CLIENT_UPDATED", cleanName, "customer", ref.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(studioId: String, customerId: String): Result<Unit> {
        val path = "studios/$studioId/customers/$customerId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBooking(
        studio: Studio,
        actorName: String,
        bookingId: String?,
        customer: Customer,
        artist: Artist,
        tattooTitle: String,
        tattooDescription: String?,
        placement: String,
        startEpochMillis: Long,
        durationMinutes: Long,
        totalPrice: Double,
        depositRequired: Double,
        status: BookingStatus,
        notes: String?,
        linkedDesignId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = bookingId.isNullOrBlank()
        val ref = if (isNew) studioDoc(studio.id).collection("bookings").document()
        else studioDoc(studio.id).collection("bookings").document(bookingId)
        return try {
            val cleanTitle = tattooTitle.trim().take(120)
            val cleanPlacement = placement.trim().take(80)
            require(cleanTitle.isNotEmpty() && cleanPlacement.isNotEmpty())
            val batch = db.batch()
            if (isNew) {
                batch.set(
                    ref,
                    filterNonNull(
                        mapOf(
                            "studioId" to studio.id,
                            "memberUids" to studio.memberUids,
                            "createdBy" to uid,
                            "customerId" to customer.id,
                            "customerName" to customer.name.take(80),
                            "artistId" to artist.id,
                            "artistName" to artist.name.take(80),
                            "tattooTitle" to cleanTitle,
                            "tattooDescription" to tattooDescription.nullIfBlank()?.take(500),
                            "placement" to cleanPlacement,
                            "startEpochMillis" to startEpochMillis,
                            "durationMinutes" to durationMinutes.coerceIn(15L, 720L),
                            "totalPrice" to totalPrice.coerceAtLeast(0.0),
                            "depositRequired" to depositRequired.coerceAtLeast(0.0),
                            "paidAmount" to 0.0,
                            "status" to status.name,
                            "notes" to notes.nullIfBlank()?.take(1000),
                            "linkedDesignId" to linkedDesignId.nullIfBlank()?.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "customerId" to customer.id,
                    "customerName" to customer.name.take(80),
                    "artistId" to artist.id,
                    "artistName" to artist.name.take(80),
                    "tattooTitle" to cleanTitle,
                    "placement" to cleanPlacement,
                    "startEpochMillis" to startEpochMillis,
                    "durationMinutes" to durationMinutes.coerceIn(15L, 720L),
                    "totalPrice" to totalPrice.coerceAtLeast(0.0),
                    "depositRequired" to depositRequired.coerceAtLeast(0.0),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tattooDescription.nullIfBlank()?.take(500)?.let { updates["tattooDescription"] = it }
                notes.nullIfBlank()?.take(1000)?.let { updates["notes"] = it }
                linkedDesignId.nullIfBlank()?.take(128)?.let { updates["linkedDesignId"] = it }
                batch.update(ref, updates)
            }
            appendActivity(
                batch,
                studio,
                uid,
                actorName,
                if (isNew) "BOOKING_CREATED" else "BOOKING_UPDATED",
                "$cleanTitle • ${customer.name} (${artist.name})",
                "booking",
                ref.id
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatus(
        studio: Studio,
        actorName: String,
        booking: Booking,
        newStatus: BookingStatus
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = studioDoc(studio.id).collection("bookings").document(booking.id)
        return try {
            val batch = db.batch()
            batch.update(
                ref,
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newStatus == BookingStatus.COMPLETED && booking.statusEnum() != BookingStatus.COMPLETED && booking.customerId.isNotBlank()) {
                val custRef = studioDoc(studio.id).collection("customers").document(booking.customerId)
                batch.update(
                    custRef,
                    mapOf(
                        "visitCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            appendActivity(
                batch,
                studio,
                uid,
                actorName,
                "BOOKING_${newStatus.name}",
                "${booking.tattooTitle} • ${booking.customerName}",
                "booking",
                booking.id
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        studio: Studio,
        actorName: String,
        booking: Booking?,
        customer: Customer?,
        customerNameFallback: String,
        amount: Double,
        paymentType: PaymentType,
        paymentMethod: PaymentMethod,
        notes: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val payRef = studioDoc(studio.id).collection("payments").document()
        return try {
            require(amount > 0.0) { "Payment amount must be greater than zero." }
            val resolvedCustomerName = (customer?.name ?: booking?.customerName ?: customerNameFallback).trim().take(80)
            require(resolvedCustomerName.isNotEmpty()) { "Customer name is required." }

            val batch = db.batch()
            batch.set(
                payRef,
                filterNonNull(
                    mapOf(
                        "studioId" to studio.id,
                        "memberUids" to studio.memberUids,
                        "createdBy" to uid,
                        "bookingId" to booking?.id?.takeIf { it.isNotBlank() },
                        "customerId" to (customer?.id ?: booking?.customerId)?.takeIf { it.isNotBlank() },
                        "customerName" to resolvedCustomerName,
                        "artistId" to booking?.artistId?.takeIf { it.isNotBlank() },
                        "artistName" to booking?.artistName?.takeIf { it.isNotBlank() },
                        "amount" to amount,
                        "paymentType" to paymentType.name,
                        "paymentMethod" to paymentMethod.name,
                        "recordedEpochMillis" to System.currentTimeMillis(),
                        "notes" to notes.nullIfBlank()?.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            val delta = if (paymentType == PaymentType.REFUND) -amount else amount
            if (booking != null) {
                val updatedPaid = (booking.paidAmount + delta).coerceAtLeast(0.0)
                batch.update(
                    studioDoc(studio.id).collection("bookings").document(booking.id),
                    mapOf(
                        "paidAmount" to updatedPaid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val custId = customer?.id ?: booking?.customerId
            if (!custId.isNullOrBlank()) {
                val custRef = studioDoc(studio.id).collection("customers").document(custId)
                val baseSpent = customer?.totalSpent ?: 0.0
                if (customer != null) {
                    batch.update(
                        custRef,
                        mapOf(
                            "totalSpent" to (baseSpent + delta).coerceAtLeast(0.0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            appendActivity(
                batch,
                studio,
                uid,
                actorName,
                "PAYMENT_${paymentType.name}",
                "$resolvedCustomerName • $amount ${studio.currency}",
                "payment",
                payRef.id
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, payRef.path)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        studio: Studio,
        actorName: String,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        vendor: String?,
        notes: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = studioDoc(studio.id).collection("expenses").document()
        return try {
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty() && amount > 0.0)
            val batch = db.batch()
            batch.set(
                ref,
                filterNonNull(
                    mapOf(
                        "studioId" to studio.id,
                        "memberUids" to studio.memberUids,
                        "createdBy" to uid,
                        "category" to category.name,
                        "title" to cleanTitle,
                        "amount" to amount,
                        "expenseEpochMillis" to System.currentTimeMillis(),
                        "vendor" to vendor.nullIfBlank()?.take(80),
                        "notes" to notes.nullIfBlank()?.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            appendActivity(batch, studio, uid, actorName, "EXPENSE_ADDED", "$cleanTitle • $amount ${studio.currency}", "expense", ref.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(studioId: String, expenseId: String): Result<Unit> {
        val path = "studios/$studioId/expenses/$expenseId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDesign(
        studio: Studio,
        actorName: String,
        designId: String?,
        title: String,
        category: String,
        tags: List<String>,
        notes: String?,
        imageUri: String?,
        favorite: Boolean,
        linkedBookingId: String?,
        linkedCustomerId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = designId.isNullOrBlank()
        val ref = if (isNew) studioDoc(studio.id).collection("designs").document()
        else studioDoc(studio.id).collection("designs").document(designId)
        return try {
            val cleanTitle = title.trim().take(100)
            val cleanCategory = category.trim().ifEmpty { "Custom" }.take(50)
            val cleanTags = tags.mapNotNull { it.trim().takeIf { t -> t.isNotEmpty() }?.take(30) }.take(10)
            require(cleanTitle.isNotEmpty())
            val batch = db.batch()
            if (isNew) {
                batch.set(
                    ref,
                    filterNonNull(
                        mapOf(
                            "studioId" to studio.id,
                            "memberUids" to studio.memberUids,
                            "createdBy" to uid,
                            "title" to cleanTitle,
                            "category" to cleanCategory,
                            "tags" to cleanTags,
                            "notes" to notes.nullIfBlank()?.take(500),
                            "imageUri" to imageUri.nullIfBlank()?.take(500),
                            "favorite" to favorite,
                            "linkedBookingId" to linkedBookingId.nullIfBlank()?.take(128),
                            "linkedCustomerId" to linkedCustomerId.nullIfBlank()?.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "category" to cleanCategory,
                    "tags" to cleanTags,
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                notes.nullIfBlank()?.take(500)?.let { updates["notes"] = it }
                imageUri.nullIfBlank()?.take(500)?.let { updates["imageUri"] = it }
                linkedBookingId.nullIfBlank()?.take(128)?.let { updates["linkedBookingId"] = it }
                linkedCustomerId.nullIfBlank()?.take(128)?.let { updates["linkedCustomerId"] = it }
                batch.update(ref, updates)
            }
            appendActivity(batch, studio, uid, actorName, if (isNew) "DESIGN_ADDED" else "DESIGN_UPDATED", cleanTitle, "design", ref.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleDesignFavorite(studioId: String, design: Design): Result<Unit> {
        val path = "studios/$studioId/designs/${design.id}"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "favorite" to !design.favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDesign(studioId: String, designId: String): Result<Unit> {
        val path = "studios/$studioId/designs/$designId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInventoryItem(
        studio: Studio,
        actorName: String,
        itemId: String?,
        name: String,
        category: String,
        quantity: Long,
        minStockAlert: Long,
        unit: String,
        unitCost: Double,
        supplier: String?,
        notes: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = itemId.isNullOrBlank()
        val ref = if (isNew) studioDoc(studio.id).collection("inventory_items").document()
        else studioDoc(studio.id).collection("inventory_items").document(itemId)
        return try {
            val cleanName = name.trim().take(100)
            val cleanCat = category.trim().ifEmpty { "Supplies" }.take(60)
            val cleanUnit = unit.trim().ifEmpty { "unit" }.take(30)
            require(cleanName.isNotEmpty() && quantity >= 0L && minStockAlert >= 0L && unitCost >= 0.0)
            val batch = db.batch()
            if (isNew) {
                batch.set(
                    ref,
                    filterNonNull(
                        mapOf(
                            "studioId" to studio.id,
                            "memberUids" to studio.memberUids,
                            "createdBy" to uid,
                            "name" to cleanName,
                            "category" to cleanCat,
                            "quantity" to quantity,
                            "minStockAlert" to minStockAlert,
                            "unit" to cleanUnit,
                            "unitCost" to unitCost,
                            "supplier" to supplier.nullIfBlank()?.take(80),
                            "notes" to notes.nullIfBlank()?.take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "category" to cleanCat,
                    "quantity" to quantity,
                    "minStockAlert" to minStockAlert,
                    "unit" to cleanUnit,
                    "unitCost" to unitCost,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                supplier.nullIfBlank()?.take(80)?.let { updates["supplier"] = it }
                notes.nullIfBlank()?.take(500)?.let { updates["notes"] = it }
                batch.update(ref, updates)
            }
            appendActivity(batch, studio, uid, actorName, if (isNew) "INVENTORY_ADDED" else "INVENTORY_UPDATED", "$cleanName ($quantity $cleanUnit)", "inventory", ref.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryStock(
        studio: Studio,
        actorName: String,
        item: InventoryItem,
        delta: Long,
        reason: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val itemRef = studioDoc(studio.id).collection("inventory_items").document(item.id)
        val txRef = studioDoc(studio.id).collection("inventory_transactions").document()
        return try {
            require(delta != 0L) { "Stock adjustment cannot be zero." }
            val resulting = (item.quantity + delta).coerceAtLeast(0L)
            val cleanReason = reason.trim().ifEmpty { if (delta > 0) "Restock" else "Studio Usage" }.take(200)
            val batch = db.batch()
            batch.update(
                itemRef,
                mapOf(
                    "quantity" to resulting,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef,
                mapOf(
                    "studioId" to studio.id,
                    "memberUids" to studio.memberUids,
                    "createdBy" to uid,
                    "itemId" to item.id,
                    "itemName" to item.name.take(100),
                    "delta" to delta,
                    "resultingQuantity" to resulting,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            appendActivity(batch, studio, uid, actorName, "STOCK_ADJUSTED", "${item.name}: ${if (delta > 0) "+$delta" else "$delta"} -> $resulting", "inventory", item.id)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, itemRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(studioId: String, itemId: String): Result<Unit> {
        val path = "studios/$studioId/inventory_items/$itemId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun appendActivity(
        batch: com.google.firebase.firestore.WriteBatch,
        studio: Studio,
        uid: String,
        actorName: String,
        actionType: String,
        summary: String,
        entityType: String,
        entityId: String
    ) {
        val logRef = studioDoc(studio.id).collection("activity_logs").document()
        batch.set(
            logRef,
            mapOf(
                "studioId" to studio.id,
                "memberUids" to studio.memberUids,
                "createdBy" to uid,
                "actorName" to actorName.trim().ifEmpty { "Studio User" }.take(80),
                "actionType" to actionType.take(40),
                "summary" to summary.take(240),
                "entityType" to entityType.take(40),
                "entityId" to entityId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
}
