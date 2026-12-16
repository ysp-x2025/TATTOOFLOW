package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.BookingStatus
import com.example.data.PaymentType
import com.example.data.Studio
import com.example.i18n.LocalAppStrings
import com.example.i18n.StudioFormatters
import com.example.ui.components.LuxuryCard
import com.example.ui.components.MetricTile
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary
import com.example.ui.viewmodel.StudioWorkspaceData
import java.math.BigDecimal

private enum class ReportRange { TODAY, DAYS_7, DAYS_30, ALL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    studio: Studio,
    data: StudioWorkspaceData,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    var range by remember { mutableStateOf(ReportRange.DAYS_30) }

    val cutoffMillis = remember(range) {
        val now = System.currentTimeMillis()
        when (range) {
            ReportRange.TODAY -> now - 86_400_000L
            ReportRange.DAYS_7 -> now - 7L * 86_400_000L
            ReportRange.DAYS_30 -> now - 30L * 86_400_000L
            ReportRange.ALL -> 0L
        }
    }

    val filteredPayments = remember(data.payments, cutoffMillis) {
        data.payments.filter { it.recordedEpochMillis >= cutoffMillis }
    }
    val filteredExpenses = remember(data.expenses, cutoffMillis) {
        data.expenses.filter { it.expenseEpochMillis >= cutoffMillis }
    }
    val filteredBookings = remember(data.bookings, cutoffMillis) {
        data.bookings.filter { it.startEpochMillis >= cutoffMillis || cutoffMillis == 0L }
    }

    val collectedRevenue = remember(filteredPayments) {
        filteredPayments.fold(BigDecimal.ZERO) { acc, p ->
            val amt = BigDecimal.valueOf(p.amount)
            if (p.typeEnum() == PaymentType.REFUND) acc.subtract(amt) else acc.add(amt)
        }.toDouble()
    }
    val totalExpenses = remember(filteredExpenses) {
        filteredExpenses.fold(BigDecimal.ZERO) { acc, e -> acc.add(BigDecimal.valueOf(e.amount)) }.toDouble()
    }
    val net = collectedRevenue - totalExpenses

    Scaffold(
        containerColor = ObsidianPrimary,
        topBar = {
            TopAppBar(
                title = { Text(strings.reportsTitle, style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.close)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianPrimary,
                    titleContentColor = studioColors.textPrimary,
                    navigationIconContentColor = studioColors.goldAccent
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ReportRange.TODAY to strings.rangeToday,
                        ReportRange.DAYS_7 to strings.range7Days,
                        ReportRange.DAYS_30 to strings.range30Days,
                        ReportRange.ALL to strings.rangeAllTime
                    ).forEach { (item, label) ->
                        FilterChip(
                            selected = range == item,
                            onClick = { range = item },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.collectedRevenueLabel,
                        value = StudioFormatters.formatMoney(collectedRevenue, studio.currency),
                        icon = Icons.Outlined.Payments,
                        accentColor = studioColors.success,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = strings.expensesTotal,
                        value = StudioFormatters.formatMoney(totalExpenses, studio.currency),
                        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        accentColor = studioColors.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = strings.netProfit,
                        value = StudioFormatters.formatMoney(net, studio.currency),
                        icon = Icons.AutoMirrored.Outlined.TrendingUp,
                        accentColor = studioColors.goldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = strings.customerGrowth,
                        value = data.customers.size.toString(),
                        icon = Icons.Outlined.Group,
                        accentColor = studioColors.info,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                LuxuryCard {
                    Text(strings.bookingsSummary, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    val total = filteredBookings.size.coerceAtLeast(1)
                    BookingStatus.entries.forEach { st ->
                        val count = filteredBookings.count { it.statusEnum() == st }
                        val ratio = count.toFloat() / total.toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(st.name, style = MaterialTheme.typography.bodySmall, color = studioColors.textSecondary)
                            Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = studioColors.textPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = studioColors.goldAccent,
                            trackColor = studioColors.surfaceElevated
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            item {
                Text(strings.artistPerformance, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
            }

            items(data.artists, key = { it.id }) { artist ->
                val artistCollected = filteredPayments
                    .filter { it.artistId == artist.id }
                    .sumOf { if (it.typeEnum() == PaymentType.REFUND) -it.amount else it.amount }
                    .coerceAtLeast(0.0)
                val artistBookings = filteredBookings.count { it.artistId == artist.id }
                val commissionEarned = artistCollected * (artist.commissionPercent / 100.0)
                LuxuryCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                            Text("${artist.specialization} • $artistBookings ${strings.assignedBookingsLabel}", style = MaterialTheme.typography.bodySmall, color = studioColors.textSecondary)
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text(StudioFormatters.formatMoney(artistCollected, studio.currency), style = MaterialTheme.typography.titleMedium, color = studioColors.success)
                            Text("${artist.commissionPercent.toInt()}% • ${StudioFormatters.formatMoney(commissionEarned, studio.currency)}", style = MaterialTheme.typography.labelSmall, color = studioColors.goldAccent)
                        }
                    }
                }
            }
        }
    }
}
