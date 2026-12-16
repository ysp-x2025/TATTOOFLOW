package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Artist
import com.example.data.Booking
import com.example.data.Payment
import com.example.data.PaymentType
import com.example.data.Studio
import com.example.i18n.LocalAppStrings
import com.example.i18n.StudioFormatters
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.ObsidianOutlinedButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistsScreen(
    studio: Studio,
    artists: List<Artist>,
    bookings: List<Booking>,
    payments: List<Payment>,
    busy: Boolean,
    onBack: () -> Unit,
    onToggleAvailability: (Artist) -> Unit,
    onSaveArtist: (
        artistId: String?,
        name: String,
        specialization: String,
        commissionPercent: Double,
        workDays: String,
        workHours: String,
        bio: String?,
        phone: String?,
        available: Boolean
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    var editingArtist by remember { mutableStateOf<Artist?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianPrimary,
        topBar = {
            TopAppBar(
                title = { Text(strings.artistsTitle, style = MaterialTheme.typography.headlineMedium) },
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingArtist = null; showEditor = true },
                containerColor = studioColors.goldAccent,
                contentColor = ObsidianPrimary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addArtist)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (artists.isEmpty()) {
                item {
                    LuxuryEmptyState(
                        icon = Icons.Outlined.Brush,
                        title = strings.noArtistsYet,
                        actionLabel = strings.addArtist,
                        onAction = { editingArtist = null; showEditor = true }
                    )
                }
            } else {
                items(artists, key = { it.id }) { artist ->
                    val assignedCount = bookings.count { it.artistId == artist.id }
                    val collected = payments
                        .filter { it.artistId == artist.id }
                        .sumOf { if (it.typeEnum() == PaymentType.REFUND) -it.amount else it.amount }
                        .coerceAtLeast(0.0)

                    LuxuryCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_artist_placeholder),
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                Text(artist.specialization, style = MaterialTheme.typography.bodySmall, color = studioColors.goldAccent)
                                Text("${artist.workDays} • ${artist.workHours}", style = MaterialTheme.typography.labelSmall, color = studioColors.textMuted)
                            }
                            StatusPill(
                                label = if (artist.available) strings.availableStatus else strings.unavailableStatus,
                                color = if (artist.available) studioColors.success else studioColors.textMuted
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${strings.assignedBookingsLabel}: $assignedCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = studioColors.textSecondary
                            )
                            Text(
                                "${strings.collectedRevenueLabel}: ${StudioFormatters.formatMoney(collected, studio.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = studioColors.success
                            )
                            Text(
                                "${artist.commissionPercent.toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = studioColors.goldHighlight
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ObsidianOutlinedButton(
                                text = strings.edit,
                                onClick = { editingArtist = artist; showEditor = true }
                            )
                            Switch(
                                checked = artist.available,
                                onCheckedChange = { onToggleAvailability(artist) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianPrimary,
                                    checkedTrackColor = studioColors.goldAccent
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ArtistEditorSheet(
            existing = editingArtist,
            busy = busy,
            onDismiss = { showEditor = false },
            onSave = { name, spec, comm, days, hours, bio, phone, avail ->
                onSaveArtist(editingArtist?.id, name, spec, comm, days, hours, bio, phone, avail)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistEditorSheet(
    existing: Artist?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String, String?, String?, Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var spec by remember { mutableStateOf(existing?.specialization ?: "") }
    var commStr by remember { mutableStateOf((existing?.commissionPercent ?: 50.0).toInt().toString()) }
    var workDays by remember { mutableStateOf(existing?.workDays ?: "Tue–Sat") }
    var workHours by remember { mutableStateOf(existing?.workHours ?: "11:00–20:00") }
    var bio by remember { mutableStateOf(existing?.bio ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = studioColors.backgroundSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (existing == null) strings.addArtist else strings.editArtist,
                style = MaterialTheme.typography.headlineMedium,
                color = studioColors.textPrimary
            )
            StudioTextField(value = name, onValueChange = { name = it; errorText = null }, label = strings.ownerDisplayNameLabel.substringBefore(" /"))
            StudioTextField(value = spec, onValueChange = { spec = it; errorText = null }, label = strings.specialtyLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(value = commStr, onValueChange = { commStr = it.filter { c -> c.isDigit() }.take(3) }, label = strings.commissionRateLabel, modifier = Modifier.weight(1f))
                StudioTextField(value = phone, onValueChange = { phone = it }, label = strings.phoneLabel, modifier = Modifier.weight(1f))
            }
            StudioTextField(value = workDays, onValueChange = { workDays = it }, label = strings.workDaysLabel)
            StudioTextField(value = workHours, onValueChange = { workHours = it }, label = strings.workHoursLabel)
            StudioTextField(value = bio, onValueChange = { bio = it }, label = strings.bioLabel, singleLine = false)

            if (!errorText.isNullOrBlank()) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    if (name.isBlank() || spec.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    onSave(name, spec, (commStr.toDoubleOrNull() ?: 50.0).coerceIn(0.0, 100.0), workDays, workHours, bio, phone, available)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
