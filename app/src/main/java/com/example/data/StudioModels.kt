package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

enum class StudioCurrency(val code: String, val label: String) {
    USD("USD", "USD ($)"),
    THB("THB", "THB (฿)"),
    MMK("MMK", "MMK (Ks)"),
    SGD("SGD", "SGD (S$)"),
    EUR("EUR", "EUR (€)"),
    GBP("GBP", "GBP (£)")
}

enum class MemberRole { OWNER, MANAGER, ARTIST, STAFF }

enum class BookingStatus { PENDING, CONFIRMED, COMPLETED, CANCELLED, NO_SHOW }

enum class PaymentType { DEPOSIT, BALANCE, FULL, REFUND }

enum class PaymentMethod { CASH, BANK_TRANSFER, CARD, OTHER }

enum class ExpenseCategory { SUPPLIES, RENT, UTILITIES, MARKETING, EQUIPMENT, OTHER }

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val activeStudioId: String? = null,
    val preferredLanguage: String = "en",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Studio(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val address: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val currency: String = "USD",
    val timezone: String = "UTC",
    val defaultLanguage: String = "en",
    val defaultDepositPercent: Long = 25L,
    val logoUri: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioMember(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val displayName: String = "",
    val email: String? = null,
    val role: String = MemberRole.STAFF.name,
    val active: Boolean = true,
    val createdBy: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): MemberRole = enumOrDefault(role, MemberRole.STAFF)
}

@Keep
@IgnoreExtraProperties
data class Artist(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val userId: String? = null,
    val name: String = "",
    val specialization: String = "",
    val bio: String? = null,
    val phone: String? = null,
    val commissionPercent: Double = 50.0,
    val workDays: String = "Tue–Sat",
    val workHours: String = "11:00–20:00",
    val available: Boolean = true,
    val avatarUri: String? = null,
    val portfolioNotes: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val dateOfBirth: String? = null,
    val notes: String? = null,
    val referenceImageUris: List<String> = emptyList(),
    val totalSpent: Double = 0.0,
    val visitCount: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val tattooTitle: String = "",
    val tattooDescription: String? = null,
    val placement: String = "",
    val startEpochMillis: Long = 0L,
    val durationMinutes: Long = 120L,
    val totalPrice: Double = 0.0,
    val depositRequired: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = BookingStatus.PENDING.name,
    val notes: String? = null,
    val linkedDesignId: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): BookingStatus = enumOrDefault(status, BookingStatus.PENDING)
    val endEpochMillis: Long get() = startEpochMillis + durationMinutes * 60_000L
    val remainingBalance: Double get() = (totalPrice - paidAmount).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val bookingId: String? = null,
    val customerId: String? = null,
    val customerName: String = "",
    val artistId: String? = null,
    val artistName: String? = null,
    val amount: Double = 0.0,
    val paymentType: String = PaymentType.DEPOSIT.name,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val recordedEpochMillis: Long = 0L,
    val notes: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): PaymentType = enumOrDefault(paymentType, PaymentType.DEPOSIT)
    fun methodEnum(): PaymentMethod = enumOrDefault(paymentMethod, PaymentMethod.CASH)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val category: String = ExpenseCategory.SUPPLIES.name,
    val title: String = "",
    val amount: Double = 0.0,
    val expenseEpochMillis: Long = 0L,
    val vendor: String? = null,
    val notes: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExpenseCategory = enumOrDefault(category, ExpenseCategory.SUPPLIES)
}

@Keep
@IgnoreExtraProperties
data class Design(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val title: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val notes: String? = null,
    val imageUri: String? = null,
    val favorite: Boolean = false,
    val linkedBookingId: String? = null,
    val linkedCustomerId: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val name: String = "",
    val category: String = "",
    val quantity: Long = 0L,
    val minStockAlert: Long = 5L,
    val unit: String = "box",
    val unitCost: Double = 0.0,
    val supplier: String? = null,
    val notes: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lowStock: Boolean get() = quantity <= minStockAlert
}

@Keep
@IgnoreExtraProperties
data class InventoryTransaction(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val delta: Long = 0L,
    val resultingQuantity: Long = 0L,
    val reason: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val studioId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val actorName: String = "",
    val actionType: String = "",
    val summary: String = "",
    val entityType: String = "",
    val entityId: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null
)

@Suppress("UNCHECKED_CAST")
fun filterNonNull(map: Map<String, Any?>): Map<String, Any> =
    map.filterValues { it != null } as Map<String, Any>

fun String?.nullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

fun serverTimestampsOnCreate(): Map<String, Any> = mapOf(
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)
