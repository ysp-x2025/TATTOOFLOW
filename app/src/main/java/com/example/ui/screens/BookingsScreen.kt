package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Artist
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.Customer
import com.example.data.Design
import com.example.data.Studio
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.StudioFormatters
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.ObsidianOutlinedButton
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary
import java.util.Calendar
import java.util.TimeZone

private enum class ScheduleRange { DAILY, WEEKLY, ALL }

@Composable
fun BookingsScreen(
    studio: Studio,
    bookings: List<Booking>,
    customers: List<Customer>,
    artists: List<Artist>,
    designs: List<Design>,
    busy: Boolean,
    openEditorTrigger: Int,
    onCheckOverlap: (artistId: String, startEpochMillis: Long, durationMinutes: Long, excludeId: String?) -> Boolean,
    onSaveBooking: (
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
    ) -> Unit,
    onUpdateStatus: (Booking, BookingStatus) -> Unit,
    onRecordDeposit: (Booking) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current

    var range by remember { mutableStateOf(ScheduleRange.ALL) }
    var selectedDayOffset by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var editingBooking by remember { mutableStateOf<Booking?>(null) }
    var showEditor by remember(openEditorTrigger) { mutableStateOf(openEditorTrigger > 0) }
    var cancelCandidate by remember { mutableStateOf<Booking?>(null) }

    val tz = remember(studio.timezone) {
        if (studio.timezone.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(studio.timezone)
    }

    val dayChoices = remember(studio.timezone) {
        val base = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        (0..6).map { offset ->
            val start = base.timeInMillis + offset * 86_400_000L
            offset to start
        }
    }

    val filteredBookings = remember(bookings, range, selectedDayOffset, statusFilter, dayChoices) {
        val startDay = dayChoices.getOrNull(selectedDayOffset)?.second ?: System.currentTimeMillis()
        val endDay = startDay + 86_400_000L
        val weekStart = dayChoices.first().second
        val weekEnd = weekStart + 7 * 86_400_000L
        bookings.filter { b ->
            val matchesRange = when (range) {
                ScheduleRange.DAILY -> b.startEpochMillis in startDay until endDay
                ScheduleRange.WEEKLY -> b.startEpochMillis in weekStart until weekEnd
                ScheduleRange.ALL -> true
            }
            val matchesStatus = statusFilter == null || b.statusEnum() == statusFilter
            matchesRange && matchesStatus
        }
    }

    Scaffold(
        containerColor = ObsidianPrimary,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingBooking = null; showEditor = true },
                containerColor = studioColors.goldAccent,
                contentColor = ObsidianPrimary,
                modifier = Modifier.testTag("add_booking_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.newBooking)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.bookingsTitle, style = MaterialTheme.typography.headlineLarge, color = studioColors.textPrimary)
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ScheduleRange.DAILY to strings.viewDaily,
                        ScheduleRange.WEEKLY to strings.viewWeekly,
                        ScheduleRange.ALL to strings.viewAll
                    ).forEach { (item, label) ->
                        FilterChip(
                            selected = range == item,
                            onClick = { range = item },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight,
                                containerColor = studioColors.surfaceElevated,
                                labelColor = studioColors.textSecondary
                            )
                        )
                    }
                }
            }

            if (range == ScheduleRange.DAILY) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(dayChoices) { (offset, epoch) ->
                            val selected = offset == selectedDayOffset
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { selectedDayOffset = offset },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) studioColors.goldTint else studioColors.cardSurface,
                                border = BorderStroke(1.dp, if (selected) studioColors.goldAccent else studioColors.border)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = StudioFormatters.formatShortDate(epoch, studio.timezone, language),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) studioColors.goldHighlight else studioColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text(strings.filterAll) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                    items(BookingStatus.entries) { st ->
                        val label = when (st) {
                            BookingStatus.PENDING -> strings.statusPending
                            BookingStatus.CONFIRMED -> strings.statusConfirmed
                            BookingStatus.COMPLETED -> strings.statusCompleted
                            BookingStatus.CANCELLED -> strings.statusCancelled
                            BookingStatus.NO_SHOW -> strings.statusNoShow
                        }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                }
            }

            if (filteredBookings.isEmpty()) {
                item {
                    LuxuryEmptyState(
                        icon = Icons.AutoMirrored.Outlined.EventNote,
                        title = strings.noBookingsYet,
                        actionLabel = strings.newBooking,
                        onAction = { editingBooking = null; showEditor = true }
                    )
                }
            } else {
                items(filteredBookings, key = { it.id }) { booking ->
                    LuxuryCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(booking.tattooTitle, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "${booking.customerName} • ${booking.artistName} • ${booking.placement}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studioColors.textSecondary
                                )
                            }
                            BookingStatusBadge(booking.statusEnum())
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = studioColors.goldAccent, modifier = Modifier.height(16.dp))
                            Text(
                                "${StudioFormatters.formatDateTime(booking.startEpochMillis, studio.timezone, language)} (${booking.durationMinutes}m)",
                                style = MaterialTheme.typography.labelMedium,
                                color = studioColors.goldAccent
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${strings.paidOfTotal}: ${StudioFormatters.formatMoney(booking.paidAmount, studio.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = studioColors.success
                            )
                            Text(
                                "${strings.remainingBalance}: ${StudioFormatters.formatMoney(booking.remainingBalance, studio.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (booking.remainingBalance > 0) studioColors.warning else studioColors.textMuted
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (booking.statusEnum()) {
                                BookingStatus.PENDING -> {
                                    ObsidianOutlinedButton(
                                        text = strings.confirmBooking,
                                        onClick = { onUpdateStatus(booking, BookingStatus.CONFIRMED) },
                                        tint = studioColors.info,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                BookingStatus.CONFIRMED -> {
                                    ObsidianOutlinedButton(
                                        text = strings.completeBooking,
                                        onClick = { onUpdateStatus(booking, BookingStatus.COMPLETED) },
                                        tint = studioColors.success,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                else -> {}
                            }
                            if (booking.remainingBalance > 0 && booking.statusEnum() != BookingStatus.CANCELLED) {
                                ObsidianOutlinedButton(
                                    text = strings.recordPayment,
                                    onClick = { onRecordDeposit(booking) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ObsidianOutlinedButton(
                                text = strings.rescheduleBooking,
                                onClick = { editingBooking = booking; showEditor = true },
                                tint = studioColors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (booking.statusEnum() in listOf(BookingStatus.PENDING, BookingStatus.CONFIRMED)) {
                                ObsidianOutlinedButton(
                                    text = strings.cancelBooking,
                                    onClick = { cancelCandidate = booking },
                                    tint = studioColors.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        BookingEditorSheet(
            studio = studio,
            existing = editingBooking,
            customers = customers,
            artists = artists,
            designs = designs,
            busy = busy,
            onCheckOverlap = onCheckOverlap,
            onDismiss = { showEditor = false },
            onSave = { cust, art, title, desc, placement, startMillis, dur, total, dep, status, notes, designId ->
                onSaveBooking(
                    editingBooking?.id,
                    cust,
                    art,
                    title,
                    desc,
                    placement,
                    startMillis,
                    dur,
                    total,
                    dep,
                    status,
                    notes,
                    designId
                )
                showEditor = false
            }
        )
    }

    cancelCandidate?.let { booking ->
        ConfirmActionDialog(
            title = strings.cancelBooking,
            body = "${booking.tattooTitle} (${booking.customerName})",
            confirmText = strings.cancelBooking,
            onConfirm = {
                onUpdateStatus(booking, BookingStatus.CANCELLED)
                cancelCandidate = null
            },
            onDismiss = { cancelCandidate = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BookingEditorSheet(
    studio: Studio,
    existing: Booking?,
    customers: List<Customer>,
    artists: List<Artist>,
    designs: List<Design>,
    busy: Boolean,
    onCheckOverlap: (artistId: String, startEpochMillis: Long, durationMinutes: Long, excludeId: String?) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCustomer by remember { mutableStateOf(customers.firstOrNull { it.id == existing?.customerId } ?: customers.firstOrNull()) }
    var selectedArtist by remember { mutableStateOf(artists.firstOrNull { it.id == existing?.artistId } ?: artists.firstOrNull()) }
    var tattooTitle by remember { mutableStateOf(existing?.tattooTitle ?: "") }
    var tattooDesc by remember { mutableStateOf(existing?.tattooDescription ?: "") }
    var placement by remember { mutableStateOf(existing?.placement ?: "") }
    var durationStr by remember { mutableStateOf((existing?.durationMinutes ?: 120L).toString()) }
    var priceStr by remember { mutableStateOf(existing?.totalPrice?.let { if (it > 0) it.toString() else "" } ?: "") }
    var depositStr by remember {
        mutableStateOf(
            existing?.depositRequired?.let { if (it > 0) it.toString() else "" } ?: ""
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var selectedDesignId by remember { mutableStateOf(existing?.linkedDesignId) }
    var selectedStatus by remember { mutableStateOf(existing?.statusEnum() ?: BookingStatus.CONFIRMED) }

    val tz = remember(studio.timezone) {
        if (studio.timezone.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(studio.timezone)
    }
    val dayOptions = remember(studio.timezone) {
        val cal = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        (0..13).map { cal.timeInMillis + it * 86_400_000L }
    }
    val timeSlots = remember { listOf(10, 11, 12, 13, 14, 15, 16, 17, 18, 19) }

    val initialCal = remember(existing, tz) {
        Calendar.getInstance(tz).apply {
            if (existing != null && existing.startEpochMillis > 0) {
                timeInMillis = existing.startEpochMillis
            }
        }
    }
    var selectedDayMillis by remember {
        mutableStateOf(
            dayOptions.firstOrNull { day ->
                existing != null && existing.startEpochMillis in day until (day + 86_400_000L)
            } ?: dayOptions.first()
        )
    }
    var selectedHour by remember {
        mutableIntStateOf(
            if (existing != null) initialCal.get(Calendar.HOUR_OF_DAY).coerceIn(10, 19) else 13
        )
    }

    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = studioColors.backgroundSecondary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (existing == null) strings.newBooking else strings.rescheduleBooking,
                style = MaterialTheme.typography.headlineMedium,
                color = studioColors.textPrimary
            )
            Spacer(Modifier.height(14.dp))

            if (customers.isEmpty() || artists.isEmpty()) {
                Text(
                    text = strings.requiredFieldsError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = studioColors.warning
                )
                Spacer(Modifier.height(16.dp))
                ObsidianOutlinedButton(text = strings.close, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                return@ModalBottomSheet
            }

            Text(strings.selectCustomer, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                customers.forEach { c ->
                    FilterChip(
                        selected = selectedCustomer?.id == c.id,
                        onClick = { selectedCustomer = c; errorText = null },
                        label = { Text(c.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(strings.selectArtist, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                artists.forEach { a ->
                    FilterChip(
                        selected = selectedArtist?.id == a.id,
                        onClick = { selectedArtist = a; errorText = null },
                        label = { Text(a.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            StudioTextField(value = tattooTitle, onValueChange = { tattooTitle = it }, label = strings.tattooTitleLabel, testTag = "booking_title_input")
            Spacer(Modifier.height(10.dp))
            StudioTextField(value = placement, onValueChange = { placement = it }, label = strings.placementLabel, testTag = "booking_placement_input")
            Spacer(Modifier.height(10.dp))
            StudioTextField(value = tattooDesc, onValueChange = { tattooDesc = it }, label = strings.tattooDescLabel, singleLine = false)

            Spacer(Modifier.height(12.dp))
            Text(strings.dateLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dayOptions) { day ->
                    FilterChip(
                        selected = selectedDayMillis == day,
                        onClick = { selectedDayMillis = day; errorText = null },
                        label = { Text(StudioFormatters.formatShortDate(day, studio.timezone, language)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(strings.timeLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(timeSlots) { hr ->
                    FilterChip(
                        selected = selectedHour == hr,
                        onClick = { selectedHour = hr; errorText = null },
                        label = { Text(String.format("%02d:00", hr)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = strings.durationLabel,
                    modifier = Modifier.weight(1f)
                )
                StudioTextField(
                    value = priceStr,
                    onValueChange = {
                        priceStr = it
                        val p = it.toDoubleOrNull()
                        if (p != null && depositStr.isBlank()) {
                            depositStr = ((p * studio.defaultDepositPercent) / 100.0).toInt().toString()
                        }
                    },
                    label = "${strings.totalPriceLabel} (${studio.currency})",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            StudioTextField(
                value = depositStr,
                onValueChange = { depositStr = it },
                label = "${strings.depositRequiredLabel} (${studio.currency})"
            )

            if (designs.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(strings.linkedDesignLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(designs) { d ->
                        FilterChip(
                            selected = selectedDesignId == d.id,
                            onClick = { selectedDesignId = if (selectedDesignId == d.id) null else d.id },
                            label = { Text(d.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel, singleLine = false)

            if (!errorText.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            Spacer(Modifier.height(18.dp))
            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    val cust = selectedCustomer
                    val art = selectedArtist
                    val dur = durationStr.toLongOrNull()?.coerceIn(15L, 720L) ?: 120L
                    val total = priceStr.toDoubleOrNull() ?: 0.0
                    val dep = depositStr.toDoubleOrNull() ?: 0.0
                    if (cust == null || art == null || tattooTitle.isBlank() || placement.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    val startMillis = selectedDayMillis + selectedHour * 3_600_000L
                    if (onCheckOverlap(art.id, startMillis, dur, existing?.id)) {
                        errorText = strings.overlapWarning
                        return@GoldPrimaryButton
                    }
                    onSave(
                        cust, art, tattooTitle, tattooDesc, placement,
                        startMillis, dur, total, dep, selectedStatus, notes, selectedDesignId
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_booking_button"
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
