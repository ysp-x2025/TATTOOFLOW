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

class StudioRepository(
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Cross-user profile observation denied." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeMyStudios(userId: String): Flow<List<Studio>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Cross-user studio query denied." }
        val path = "studios"
        emitAll(
            db.collection("studios")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Studio::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeStudioMembers(studioId: String, userId: String): Flow<List<StudioMember>> = flow {
        val uid = requireUserId()
        require(uid == userId && studioId.isNotBlank())
        val path = "studios/$studioId/members"
        emitAll(
            db.collection("studios").document(studioId).collection("members")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudioMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeActivityLogs(studioId: String, userId: String): Flow<List<ActivityLog>> = flow {
        val uid = requireUserId()
        require(uid == userId && studioId.isNotBlank())
        val path = "studios/$studioId/activity_logs"
        emitAll(
            db.collection("studios").document(studioId).collection("activity_logs")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(30)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        preferredLanguage: String
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanName = displayName.trim().ifEmpty { "Studio Owner" }.take(80)
            if (!snap.exists()) {
                val payload = filterNonNull(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "email" to email.nullIfBlank()?.take(120),
                        "photoUrl" to photoUrl.nullIfBlank()?.take(500),
                        "preferredLanguage" to preferredLanguage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.set(payload).await()
            } else {
                val updates = filterNonNull(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to email.nullIfBlank()?.take(120),
                        "photoUrl" to photoUrl.nullIfBlank()?.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(languageCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to languageCode,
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

    suspend fun setActiveStudio(studioId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "activeStudioId" to studioId,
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

    suspend fun createStudioOnboarding(
        studioName: String,
        ownerDisplayName: String,
        ownerEmail: String?,
        artistSpecialty: String,
        address: String?,
        phone: String?,
        studioEmail: String?,
        currency: String,
        timezone: String,
        defaultLanguage: String,
        defaultDepositPercent: Long
    ): Result<String> {
        var path = "studios"
        return try {
            val uid = requireUserId()
            val cleanStudio = studioName.trim().take(80)
            val cleanOwner = ownerDisplayName.trim().take(80)
            require(cleanStudio.length >= 2) { "Studio name must be at least 2 characters." }
            require(cleanOwner.isNotEmpty()) { "Owner name is required." }

            val studioRef = db.collection("studios").document()
            val studioId = studioRef.id
            path = studioRef.path
            val memberRef = studioRef.collection("members").document(uid)
            val artistRef = studioRef.collection("artists").document()
            val userRef = db.collection("users").document(uid)
            val logRef = studioRef.collection("activity_logs").document()

            val batch = db.batch()
            val memberUids = listOf(uid)

            batch.set(
                studioRef,
                filterNonNull(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to memberUids,
                        "name" to cleanStudio,
                        "address" to address.nullIfBlank()?.take(200),
                        "phone" to phone.nullIfBlank()?.take(40),
                        "email" to studioEmail.nullIfBlank()?.take(120),
                        "currency" to currency,
                        "timezone" to timezone.ifBlank { "UTC" }.take(64),
                        "defaultLanguage" to defaultLanguage,
                        "defaultDepositPercent" to defaultDepositPercent.coerceIn(0L, 100L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            batch.set(
                memberRef,
                filterNonNull(
                    mapOf(
                        "studioId" to studioId,
                        "userId" to uid,
                        "memberUids" to memberUids,
                        "displayName" to cleanOwner,
                        "email" to ownerEmail.nullIfBlank()?.take(120),
                        "role" to MemberRole.OWNER.name,
                        "active" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            batch.set(
                artistRef,
                filterNonNull(
                    mapOf(
                        "studioId" to studioId,
                        "memberUids" to memberUids,
                        "createdBy" to uid,
                        "userId" to uid,
                        "name" to cleanOwner,
                        "specialization" to artistSpecialty.trim().ifEmpty { "Fine Line & Custom" }.take(100),
                        "commissionPercent" to 100.0,
                        "workDays" to "Tue–Sat",
                        "workHours" to "11:00–20:00",
                        "available" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                batch.set(
                    userRef,
                    filterNonNull(
                        mapOf(
                            "userId" to uid,
                            "displayName" to cleanOwner,
                            "email" to ownerEmail.nullIfBlank()?.take(120),
                            "activeStudioId" to studioId,
                            "preferredLanguage" to defaultLanguage,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "activeStudioId" to studioId,
                        "preferredLanguage" to defaultLanguage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                logRef,
                mapOf(
                    "studioId" to studioId,
                    "memberUids" to memberUids,
                    "createdBy" to uid,
                    "actorName" to cleanOwner,
                    "actionType" to "STUDIO_CREATED",
                    "summary" to "Created studio $cleanStudio",
                    "entityType" to "studio",
                    "entityId" to studioId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(studioId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudio(
        studio: Studio,
        name: String,
        address: String?,
        phone: String?,
        email: String?,
        currency: String,
        timezone: String,
        defaultLanguage: String,
        defaultDepositPercent: Long
    ): Result<Unit> {
        val path = "studios/${studio.id}"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim().take(80),
                "currency" to currency,
                "timezone" to timezone.ifBlank { "UTC" }.take(64),
                "defaultLanguage" to defaultLanguage,
                "defaultDepositPercent" to defaultDepositPercent.coerceIn(0L, 100L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            address.nullIfBlank()?.take(200)?.let { updates["address"] = it }
            phone.nullIfBlank()?.take(40)?.let { updates["phone"] = it }
            email.nullIfBlank()?.take(120)?.let { updates["email"] = it }
            db.collection("studios").document(studio.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudioMember(
        studio: Studio,
        memberUid: String,
        displayName: String,
        email: String?,
        role: MemberRole
    ): Result<Unit> {
        val cleanMemberUid = memberUid.trim()
        val path = "studios/${studio.id}/members/$cleanMemberUid"
        return try {
            val uid = requireUserId()
            require(cleanMemberUid.matches(Regex("^[a-zA-Z0-9_\\-]{2,128}$"))) {
                "Invalid member UID format."
            }
            val updatedMemberUids = (studio.memberUids + cleanMemberUid).distinct().take(25)
            val batch = db.batch()
            val studioRef = db.collection("studios").document(studio.id)
            batch.update(
                studioRef,
                mapOf(
                    "memberUids" to updatedMemberUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                studioRef.collection("members").document(cleanMemberUid),
                filterNonNull(
                    mapOf(
                        "studioId" to studio.id,
                        "userId" to cleanMemberUid,
                        "memberUids" to updatedMemberUids,
                        "displayName" to displayName.trim().take(80),
                        "email" to email.nullIfBlank()?.take(120),
                        "role" to role.name,
                        "active" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    internal fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
