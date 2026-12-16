package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityLog
import com.example.data.BookingStatus
import com.example.data.Studio
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.StudioFormatters
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.LuxuryCard
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.MetricTile
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary
import com.example.ui.viewmodel.FinanceMetrics
import com.example.ui.viewmodel.StudioWorkspaceData
import java.util.Calendar
import java.util.TimeZone

@Composable
fun DashboardScreen(
    studio: Studio,
    data: StudioWorkspaceData,
    metrics: FinanceMetrics,
    activityLogs: List<ActivityLog>,
    onQuickNewBooking: () -> Unit,
    onQuickAddCustomer: () -> Unit,
    onQuickRecordPayment: () -> Unit,
    onQuickAddDesign: () -> Unit,
    onOpenBookings: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenArtists: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current

    val tz = remember(studio.timezone) {
        if (studio.timezone.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(studio.timezone)
    }
    val (todayStart, todayEnd) = remember(studio.timezone) {
        val cal = Calendar.getInstance(tz).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        start to (start + 86_400_000L)
    }

    val todaysSessions = remember(data.bookings, todayStart, todayEnd) {
        data.bookings.filter {
            it.startEpochMillis in todayStart until todayEnd &&
                it.statusEnum() !in listOf(BookingStatus.CANCELLED, BookingStatus.NO_SHOW)
        }
    }
    val upcoming = remember(data.bookings) {
        val now = System.currentTimeMillis() - 3_600_000L
        data.bookings
            .filter {
                it.startEpochMillis >= now &&
                    it.statusEnum() in listOf(BookingStatus.PENDING, BookingStatus.CONFIRMED)
            }
            .take(5)
    }
    val activeArtistCount = remember(data.artists) { data.artists.count { it.available } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero),
                    contentDescription = studio.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ObsidianPrimary.copy(alpha = 0.92f), ObsidianPrimary.copy(alpha = 0.52f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = strings.dashboardSubtitle.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = studioColors.goldAccent
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = studio.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = studioColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${studio.currency} • ${studio.timezone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = studioColors.textSecondary
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.todaysAppointments,
                        value = todaysSessions.size.toString(),
                        icon = Icons.Outlined.CalendarToday,
                        accentColor = studioColors.goldAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenBookings
                    )
                    MetricTile(
                        title = strings.monthlyCollected,
                        value = StudioFormatters.formatMoney(metrics.collectedMonth, studio.currency),
                        icon = Icons.Outlined.Payments,
                        accentColor = studioColors.success,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFinance
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.outstandingBalance,
                        value = StudioFormatters.formatMoney(metrics.outstandingBalance, studio.currency),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accentColor = studioColors.warning,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFinance
                    )
                    MetricTile(
                        title = "${strings.totalCustomers} / ${strings.activeArtists}",
                        value = "${data.customers.size} • $activeArtistCount",
                        icon = Icons.Outlined.Group,
                        accentColor = studioColors.info,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenArtists
                    )
                }
            }
        }

        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                color = studioColors.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill(
                        label = strings.newBooking,
                        icon = Icons.Outlined.Add,
                        onClick = onQuickNewBooking,
                        testTag = "quick_new_booking"
                    )
                }
                item {
                    QuickActionPill(
                        label = strings.addCustomer,
                        icon = Icons.Outlined.PersonAdd,
                        onClick = onQuickAddCustomer,
                        testTag = "quick_add_customer"
                    )
                }
                item {
                    QuickActionPill(
                        label = strings.recordPayment,
                        icon = Icons.Outlined.Payments,
                        onClick = onQuickRecordPayment,
                        testTag = "quick_record_payment"
                    )
                }
                item {
                    QuickActionPill(
                        label = strings.addDesign,
                        icon = Icons.Outlined.Palette,
                        onClick = onQuickAddDesign,
                        testTag = "quick_add_design"
                    )
                }
            }
        }

        item {
            LuxuryCard {
                Text(
                    text = strings.bookingStatusOverview,
                    style = MaterialTheme.typography.titleMedium,
                    color = studioColors.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val counts = remember(data.bookings) {
                        BookingStatus.entries.associateWith { st -> data.bookings.count { it.statusEnum() == st } }
                    }
                    StatusCountColumn(strings.statusPending, counts[BookingStatus.PENDING] ?: 0, studioColors.warning)
                    StatusCountColumn(strings.statusConfirmed, counts[BookingStatus.CONFIRMED] ?: 0, studioColors.info)
                    StatusCountColumn(strings.statusCompleted, counts[BookingStatus.COMPLETED] ?: 0, studioColors.success)
                    StatusCountColumn(strings.statusCancelled, counts[BookingStatus.CANCELLED] ?: 0, studioColors.error)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.upcomingSchedule,
                    style = MaterialTheme.typography.titleMedium,
                    color = studioColors.textPrimary
                )
                Text(
                    text = strings.viewAll,
                    style = MaterialTheme.typography.labelLarge,
                    color = studioColors.goldAccent,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onOpenBookings() }
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                )
            }
        }

        if (upcoming.isEmpty()) {
            item {
                LuxuryEmptyState(
                    icon = Icons.Outlined.EventAvailable,
                    title = strings.noUpcomingBookings,
                    actionLabel = strings.newBooking,
                    onAction = onQuickNewBooking
                )
            }
        } else {
            items(upcoming, key = { it.id }) { booking ->
                LuxuryCard(onClick = onOpenBookings) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = booking.tattooTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = studioColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${booking.customerName} • ${booking.artistName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = studioColors.textSecondary
                            )
                        }
                        BookingStatusBadge(booking.statusEnum())
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = StudioFormatters.formatDateTime(booking.startEpochMillis, studio.timezone, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = studioColors.goldAccent
                        )
                        Text(
                            text = "${StudioFormatters.formatMoney(booking.paidAmount, studio.currency)} / ${StudioFormatters.formatMoney(booking.totalPrice, studio.currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = studioColors.textSecondary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.recentActivity,
                style = MaterialTheme.typography.titleMedium,
                color = studioColors.textPrimary
            )
        }

        if (activityLogs.isEmpty()) {
            item {
                LuxuryCard {
                    Text(
                        text = strings.noRecentActivity,
                        style = MaterialTheme.typography.bodyMedium,
                        color = studioColors.textMuted
                    )
                }
            }
        } else {
            items(activityLogs.take(6), key = { it.id }) { log ->
                LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(studioColors.goldTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Brush, contentDescription = null, tint = studioColors.goldAccent, modifier = Modifier.size(16.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = studioColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${log.actorName} • ${log.actionType}",
                                style = MaterialTheme.typography.labelSmall,
                                color = studioColors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val studioColors = LocalStudioColors.current
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = studioColors.cardSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, studioColors.goldAccent.copy(alpha = 0.4f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = studioColors.goldAccent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = studioColors.textPrimary)
        }
    }
}

@Composable
private fun StatusCountColumn(label: String, count: Int, color: Color) {
    val studioColors = LocalStudioColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count.toString(), style = MaterialTheme.typography.titleLarge, color = color)
        Spacer(Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = studioColors.textSecondary)
    }
}
