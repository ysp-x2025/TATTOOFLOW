package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.Payment
import com.example.data.PaymentMethod
import com.example.data.PaymentType
import com.example.data.Studio
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.StudioFormatters
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.MetricTile
import com.example.ui.components.ObsidianOutlinedButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.viewmodel.FinanceMetrics

private enum class FinanceTab { PAYMENTS, EXPENSES, BALANCES }

@Composable
fun FinanceScreen(
    studio: Studio,
    metrics: FinanceMetrics,
    payments: List<Payment>,
    expenses: List<Expense>,
    bookings: List<Booking>,
    customers: List<Customer>,
    busy: Boolean,
    openPaymentTrigger: Int,
    preselectedBooking: Booking?,
    onRecordPayment: (
        booking: Booking?,
        customer: Customer?,
        customerNameFallback: String,
        amount: Double,
        paymentType: PaymentType,
        paymentMethod: PaymentMethod,
        notes: String?
    ) -> Unit,
    onAddExpense: (
        category: ExpenseCategory,
        title: String,
        amount: Double,
        vendor: String?,
        notes: String?
    ) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current

    var activeTab by remember { mutableStateOf(FinanceTab.PAYMENTS) }
    var showPaymentSheet by remember(openPaymentTrigger) { mutableStateOf(openPaymentTrigger > 0) }
    var paymentTargetBooking by remember(openPaymentTrigger, preselectedBooking) { mutableStateOf(preselectedBooking) }
    var showExpenseSheet by remember { mutableStateOf(false) }

    val openBalanceBookings = remember(bookings) {
        bookings.filter {
            it.remainingBalance > 0 && it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.NO_SHOW)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.financeTitle, style = MaterialTheme.typography.headlineLarge, color = studioColors.textPrimary)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.revenueToday,
                        value = StudioFormatters.formatMoney(metrics.collectedToday, studio.currency),
                        icon = Icons.Outlined.Payments,
                        accentColor = studioColors.success,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = strings.revenueWeek,
                        value = StudioFormatters.formatMoney(metrics.collectedWeek, studio.currency),
                        icon = Icons.AutoMirrored.Outlined.TrendingUp,
                        accentColor = studioColors.goldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.revenueMonth,
                        value = StudioFormatters.formatMoney(metrics.collectedMonth, studio.currency),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = studioColors.info,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = strings.netProfit,
                        value = StudioFormatters.formatMoney(metrics.netCashflow, studio.currency),
                        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        accentColor = if (metrics.netCashflow >= 0) studioColors.success else studioColors.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GoldPrimaryButton(
                    text = strings.recordPayment,
                    icon = Icons.Outlined.Add,
                    onClick = { paymentTargetBooking = null; showPaymentSheet = true },
                    modifier = Modifier.weight(1f),
                    testTag = "finance_record_payment_btn"
                )
                ObsidianOutlinedButton(
                    text = strings.addExpense,
                    icon = Icons.Outlined.Add,
                    onClick = { showExpenseSheet = true },
                    modifier = Modifier.weight(1f),
                    testTag = "finance_add_expense_btn"
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    FinanceTab.PAYMENTS to strings.tabPayments,
                    FinanceTab.EXPENSES to strings.tabExpenses,
                    FinanceTab.BALANCES to "${strings.tabBalances} (${openBalanceBookings.size})"
                ).forEach { (tab, label) ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }
        }

        when (activeTab) {
            FinanceTab.PAYMENTS -> {
                if (payments.isEmpty()) {
                    item {
                        LuxuryEmptyState(
                            icon = Icons.Outlined.Payments,
                            title = strings.noPaymentsYet,
                            actionLabel = strings.recordPayment,
                            onAction = { paymentTargetBooking = null; showPaymentSheet = true }
                        )
                    }
                } else {
                    items(payments, key = { it.id }) { p ->
                        val isRefund = p.typeEnum() == PaymentType.REFUND
                        LuxuryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.customerName, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                    Text(
                                        "${p.paymentType} • ${p.paymentMethod} • ${StudioFormatters.formatDateTime(p.recordedEpochMillis, studio.timezone, language)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = studioColors.textSecondary
                                    )
                                }
                                Text(
                                    text = (if (isRefund) "-" else "+") + StudioFormatters.formatMoney(p.amount, studio.currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isRefund) studioColors.error else studioColors.success
                                )
                            }
                        }
                    }
                }
            }

            FinanceTab.EXPENSES -> {
                if (expenses.isEmpty()) {
                    item {
                        LuxuryEmptyState(
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            title = strings.noExpensesYet,
                            actionLabel = strings.addExpense,
                            onAction = { showExpenseSheet = true }
                        )
                    }
                } else {
                    items(expenses, key = { it.id }) { exp ->
                        LuxuryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.title, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                    Text(
                                        "${exp.category} • ${StudioFormatters.formatDate(exp.expenseEpochMillis, studio.timezone, language)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = studioColors.textSecondary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "-${StudioFormatters.formatMoney(exp.amount, studio.currency)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = studioColors.error
                                    )
                                    IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = strings.delete, tint = studioColors.textMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FinanceTab.BALANCES -> {
                if (openBalanceBookings.isEmpty()) {
                    item {
                        LuxuryEmptyState(icon = Icons.Outlined.AccountBalanceWallet, title = strings.noBookingsYet)
                    }
                } else {
                    items(openBalanceBookings, key = { it.id }) { b ->
                        LuxuryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${b.customerName} — ${b.tattooTitle}", style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                    Text(
                                        "${strings.paidOfTotal}: ${StudioFormatters.formatMoney(b.paidAmount, studio.currency)} / ${StudioFormatters.formatMoney(b.totalPrice, studio.currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = studioColors.textSecondary
                                    )
                                }
                                StatusPill(
                                    label = StudioFormatters.formatMoney(b.remainingBalance, studio.currency),
                                    color = studioColors.warning
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ObsidianOutlinedButton(
                                text = strings.recordPayment,
                                onClick = { paymentTargetBooking = b; showPaymentSheet = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPaymentSheet) {
        RecordPaymentSheet(
            studio = studio,
            initialBooking = paymentTargetBooking,
            bookings = bookings.filter { it.statusEnum() != BookingStatus.CANCELLED },
            customers = customers,
            busy = busy,
            onDismiss = { showPaymentSheet = false },
            onSave = { booking, customer, fallbackName, amount, type, method, notes ->
                onRecordPayment(booking, customer, fallbackName, amount, type, method, notes)
                showPaymentSheet = false
            }
        )
    }

    if (showExpenseSheet) {
        AddExpenseSheet(
            studio = studio,
            busy = busy,
            onDismiss = { showExpenseSheet = false },
            onSave = { cat, title, amt, vendor, notes ->
                onAddExpense(cat, title, amt, vendor, notes)
                showExpenseSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentSheet(
    studio: Studio,
    initialBooking: Booking?,
    bookings: List<Booking>,
    customers: List<Customer>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Booking?, Customer?, String, Double, PaymentType, PaymentMethod, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedBooking by remember { mutableStateOf(initialBooking) }
    var selectedCustomer by remember {
        mutableStateOf(customers.firstOrNull { it.id == initialBooking?.customerId })
    }
    var customerNameFallback by remember { mutableStateOf(initialBooking?.customerName ?: "") }
    var amountStr by remember {
        mutableStateOf(
            initialBooking?.let {
                if (it.paidAmount == 0.0 && it.depositRequired > 0) it.depositRequired.toString()
                else if (it.remainingBalance > 0) it.remainingBalance.toString()
                else ""
            } ?: ""
        )
    }
    var paymentType by remember { mutableStateOf(if (initialBooking?.paidAmount == 0.0) PaymentType.DEPOSIT else PaymentType.BALANCE) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = studioColors.backgroundSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.recordPayment, style = MaterialTheme.typography.headlineMedium, color = studioColors.textPrimary)

            if (bookings.isNotEmpty()) {
                Text(strings.selectBookingOptional, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bookings.take(8).forEach { b ->
                        FilterChip(
                            selected = selectedBooking?.id == b.id,
                            onClick = {
                                selectedBooking = if (selectedBooking?.id == b.id) null else b
                                selectedBooking?.let { picked ->
                                    selectedCustomer = customers.firstOrNull { it.id == picked.customerId }
                                    customerNameFallback = picked.customerName
                                }
                            },
                            label = { Text("${b.customerName} • ${b.tattooTitle}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                }
            }

            StudioTextField(
                value = customerNameFallback,
                onValueChange = { customerNameFallback = it; errorText = null },
                label = strings.selectCustomer
            )
            StudioTextField(
                value = amountStr,
                onValueChange = { amountStr = it; errorText = null },
                label = "${strings.amountLabel} (${studio.currency})",
                testTag = "payment_amount_input"
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PaymentType.DEPOSIT to strings.paymentTypeDeposit,
                    PaymentType.BALANCE to strings.paymentTypeBalance,
                    PaymentType.FULL to strings.paymentTypeFull,
                    PaymentType.REFUND to strings.paymentTypeRefund
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = paymentType == type,
                        onClick = { paymentType = type },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PaymentMethod.CASH to strings.methodCash,
                    PaymentMethod.BANK_TRANSFER to strings.methodBankTransfer,
                    PaymentMethod.CARD to strings.methodCard,
                    PaymentMethod.OTHER to strings.methodOther
                ).forEach { (method, label) ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel)

            if (!errorText.isNullOrBlank()) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val name = selectedCustomer?.name ?: selectedBooking?.customerName ?: customerNameFallback
                    if (amt <= 0.0 || name.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    onSave(selectedBooking, selectedCustomer, name, amt, paymentType, paymentMethod, notes)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_payment_button"
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseSheet(
    studio: Studio,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, String, Double, String?, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var category by remember { mutableStateOf(ExpenseCategory.SUPPLIES) }
    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = studioColors.backgroundSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.addExpense, style = MaterialTheme.typography.headlineMedium, color = studioColors.textPrimary)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ExpenseCategory.SUPPLIES to strings.expenseSupplies,
                    ExpenseCategory.RENT to strings.expenseRent,
                    ExpenseCategory.UTILITIES to strings.expenseUtilities,
                    ExpenseCategory.MARKETING to strings.expenseMarketing,
                    ExpenseCategory.EQUIPMENT to strings.expenseEquipment,
                    ExpenseCategory.OTHER to strings.expenseOther
                ).forEach { (cat, label) ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            StudioTextField(value = title, onValueChange = { title = it; errorText = null }, label = strings.categoryLabel)
            StudioTextField(value = amountStr, onValueChange = { amountStr = it; errorText = null }, label = "${strings.amountLabel} (${studio.currency})")
            StudioTextField(value = vendor, onValueChange = { vendor = it }, label = strings.vendorLabel)
            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel)

            if (!errorText.isNullOrBlank()) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (title.isBlank() || amt <= 0.0) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    onSave(category, title, amt, vendor, notes)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
