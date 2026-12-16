package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Artist
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.Customer
import com.example.data.Design
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.InventoryItem
import com.example.data.InventoryTransaction
import com.example.data.Payment
import com.example.data.PaymentMethod
import com.example.data.PaymentType
import com.example.data.Studio
import com.example.data.StudioOperationsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Calendar
import java.util.TimeZone

data class StudioWorkspaceData(
    val artists: List<Artist> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val designs: List<Design> = emptyList(),
    val inventoryItems: List<InventoryItem> = emptyList(),
    val inventoryTransactions: List<InventoryTransaction> = emptyList()
)

data class FinanceMetrics(
    val collectedToday: Double = 0.0,
    val collectedWeek: Double = 0.0,
    val collectedMonth: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netCashflow: Double = 0.0,
    val outstandingBalance: Double = 0.0
)

class StudioWorkspaceViewModel(
    private val repository: StudioOperationsRepository,
    private val studioId: String
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val workspaceState: StateFlow<UiState<StudioWorkspaceData>> = combine(
        combine(
            repository.observeArtists(studioId),
            repository.observeCustomers(studioId),
            repository.observeBookings(studioId),
            repository.observePayments(studioId)
        ) { artists, customers, bookings, payments ->
            StudioWorkspaceData(
                artists = artists,
                customers = customers,
                bookings = bookings,
                payments = payments
            )
        },
        combine(
            repository.observeExpenses(studioId),
            repository.observeDesigns(studioId),
            repository.observeInventoryItems(studioId),
            repository.observeInventoryTransactions(studioId)
        ) { expenses, designs, inventory, txs ->
            Quad(expenses, designs, inventory, txs)
        }
    ) { first, second ->
        first.copy(
            expenses = second.a,
            designs = second.b,
            inventoryItems = second.c,
            inventoryTransactions = second.d
        )
    }
        .toUiState("WorkspaceVM", "Failed to load studio workspace")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun clearFeedback() {
        _feedback.value = null
    }

    fun hasArtistOverlap(
        bookings: List<Booking>,
        artistId: String,
        startEpochMillis: Long,
        durationMinutes: Long,
        excludeBookingId: String? = null
    ): Boolean {
        val newEnd = startEpochMillis + durationMinutes * 60_000L
        return bookings.any { b ->
            b.id != excludeBookingId &&
                b.artistId == artistId &&
                b.statusEnum() in listOf(BookingStatus.PENDING, BookingStatus.CONFIRMED) &&
                startEpochMillis < b.endEpochMillis &&
                newEnd > b.startEpochMillis
        }
    }

    fun computeFinanceMetrics(data: StudioWorkspaceData, timezoneId: String): FinanceMetrics {
        val tz = if (timezoneId.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(timezoneId)
        val cal = Calendar.getInstance(tz)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis

        val weekCal = Calendar.getInstance(tz).apply {
            timeInMillis = startOfDay
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        }
        val startOfWeek = weekCal.timeInMillis

        val monthCal = Calendar.getInstance(tz).apply {
            timeInMillis = startOfDay
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val startOfMonth = monthCal.timeInMillis

        fun sumPaymentsSince(since: Long): BigDecimal =
            data.payments.filter { it.recordedEpochMillis >= since }.fold(BigDecimal.ZERO) { acc, p ->
                val amt = BigDecimal.valueOf(p.amount)
                if (p.typeEnum() == PaymentType.REFUND) acc.subtract(amt) else acc.add(amt)
            }

        val totalCollected = sumPaymentsSince(0L)
        val totalExpenses = data.expenses.fold(BigDecimal.ZERO) { acc, e ->
            acc.add(BigDecimal.valueOf(e.amount))
        }
        val outstanding = data.bookings
            .filter { it.statusEnum() != BookingStatus.CANCELLED && it.statusEnum() != BookingStatus.NO_SHOW }
            .fold(BigDecimal.ZERO) { acc, b ->
                acc.add(BigDecimal.valueOf(b.remainingBalance))
            }

        return FinanceMetrics(
            collectedToday = sumPaymentsSince(startOfDay).toDouble().coerceAtLeast(0.0),
            collectedWeek = sumPaymentsSince(startOfWeek).toDouble().coerceAtLeast(0.0),
            collectedMonth = sumPaymentsSince(startOfMonth).toDouble().coerceAtLeast(0.0),
            totalCollected = totalCollected.toDouble(),
            totalExpenses = totalExpenses.toDouble(),
            netCashflow = totalCollected.subtract(totalExpenses).toDouble(),
            outstandingBalance = outstanding.toDouble()
        )
    }

    fun saveBooking(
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
        linkedDesignId: String?,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveBooking(
                studio, actorName, bookingId, customer, artist, tattooTitle,
                tattooDescription, placement, startEpochMillis, durationMinutes,
                totalPrice, depositRequired, status, notes, linkedDesignId
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Booking failed" }
        }
    }

    fun updateBookingStatus(
        studio: Studio,
        actorName: String,
        booking: Booking,
        newStatus: BookingStatus,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateBookingStatus(studio, actorName, booking, newStatus)
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update status" }
        }
    }

    fun saveCustomer(
        studio: Studio,
        actorName: String,
        customerId: String?,
        name: String,
        phone: String,
        email: String?,
        dateOfBirth: String?,
        notes: String?,
        referenceImageUris: List<String>,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveCustomer(
                studio, actorName, customerId, name, phone, email, dateOfBirth, notes, referenceImageUris
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save client" }
        }
    }

    fun deleteCustomer(customerId: String, successMessage: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.deleteCustomer(studioId, customerId)
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to delete client" }
        }
    }

    fun saveArtist(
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
        available: Boolean,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveArtist(
                studio, actorName, artistId, name, specialization, commissionPercent,
                workDays, workHours, bio, phone, available
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save artist" }
        }
    }

    fun toggleArtistAvailability(studio: Studio, artist: Artist) {
        viewModelScope.launch {
            repository.toggleArtistAvailability(studio, artist)
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update availability" }
        }
    }

    fun recordPayment(
        studio: Studio,
        actorName: String,
        booking: Booking?,
        customer: Customer?,
        customerNameFallback: String,
        amount: Double,
        paymentType: PaymentType,
        paymentMethod: PaymentMethod,
        notes: String?,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val resolvedCustomer = customer ?: (workspaceState.value as? UiState.Success)?.data?.customers
                ?.firstOrNull { it.id == booking?.customerId }
            val res = repository.recordPayment(
                studio, actorName, booking, resolvedCustomer, customerNameFallback,
                amount, paymentType, paymentMethod, notes
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to record payment" }
        }
    }

    fun addExpense(
        studio: Studio,
        actorName: String,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        vendor: String?,
        notes: String?,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.addExpense(studio, actorName, category, title, amount, vendor, notes)
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save expense" }
        }
    }

    fun deleteExpense(expenseId: String, successMessage: String) {
        viewModelScope.launch {
            repository.deleteExpense(studioId, expenseId)
                .onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to delete expense" }
        }
    }

    fun saveDesign(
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
        linkedCustomerId: String?,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveDesign(
                studio, actorName, designId, title, category, tags, notes,
                imageUri, favorite, linkedBookingId, linkedCustomerId
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save design" }
        }
    }

    fun toggleDesignFavorite(design: Design) {
        viewModelScope.launch {
            repository.toggleDesignFavorite(studioId, design)
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update favorite" }
        }
    }

    fun deleteDesign(designId: String, successMessage: String) {
        viewModelScope.launch {
            repository.deleteDesign(studioId, designId)
                .onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to delete design" }
        }
    }

    fun saveInventoryItem(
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
        notes: String?,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveInventoryItem(
                studio, actorName, itemId, name, category, quantity, minStockAlert, unit, unitCost, supplier, notes
            )
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save inventory item" }
        }
    }

    fun adjustInventoryStock(
        studio: Studio,
        actorName: String,
        item: InventoryItem,
        delta: Long,
        reason: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.adjustInventoryStock(studio, actorName, item, delta, reason)
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to adjust stock" }
        }
    }

    fun deleteInventoryItem(itemId: String, successMessage: String) {
        viewModelScope.launch {
            repository.deleteInventoryItem(studioId, itemId)
                .onSuccess { _feedback.value = successMessage }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to delete item" }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
