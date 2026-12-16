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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ActivityLog
import com.example.data.MemberRole
import com.example.data.Studio
import com.example.data.StudioCurrency
import com.example.data.StudioMember
import com.example.data.UserProfile
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianOutlinedButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary

@Composable
fun MoreScreen(
    studio: Studio,
    artistsCount: Int,
    designsCount: Int,
    lowStockCount: Int,
    onOpenArtists: () -> Unit,
    onOpenDesigns: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.moreTitle, style = MaterialTheme.typography.headlineLarge, color = studioColors.textPrimary)
            Text(studio.name, style = MaterialTheme.typography.bodySmall, color = studioColors.goldAccent)
        }
        item {
            MoreModuleRow(
                icon = Icons.Outlined.Brush,
                title = strings.artistsTitle,
                badge = "$artistsCount",
                onClick = onOpenArtists,
                testTag = "more_artists_btn"
            )
        }
        item {
            MoreModuleRow(
                icon = Icons.Outlined.Palette,
                title = strings.designsTitle,
                badge = "$designsCount",
                onClick = onOpenDesigns,
                testTag = "more_designs_btn"
            )
        }
        item {
            MoreModuleRow(
                icon = Icons.Outlined.Inventory2,
                title = strings.inventoryTitle,
                badge = if (lowStockCount > 0) "$lowStockCount ${strings.lowStockAlert}" else null,
                badgeWarning = lowStockCount > 0,
                onClick = onOpenInventory,
                testTag = "more_inventory_btn"
            )
        }
        item {
            MoreModuleRow(
                icon = Icons.Outlined.Assessment,
                title = strings.reportsTitle,
                onClick = onOpenReports,
                testTag = "more_reports_btn"
            )
        }
        item {
            MoreModuleRow(
                icon = Icons.Outlined.Settings,
                title = strings.settingsTitle,
                onClick = onOpenSettings,
                testTag = "more_settings_btn"
            )
        }
    }
}

@Composable
private fun MoreModuleRow(
    icon: ImageVector,
    title: String,
    badge: String? = null,
    badgeWarning: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val studioColors = LocalStudioColors.current
    LuxuryCard(
        modifier = Modifier.testTag(testTag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = studioColors.goldAccent, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!badge.isNullOrBlank()) {
                    StatusPill(
                        label = badge,
                        color = if (badgeWarning) studioColors.warning else studioColors.goldAccent
                    )
                }
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = studioColors.textMuted)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    studio: Studio,
    userProfile: UserProfile?,
    members: List<StudioMember>,
    activityLogs: List<ActivityLog>,
    busy: Boolean,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateStudio: (
        name: String,
        address: String,
        phone: String,
        email: String,
        currency: String,
        timezone: String,
        language: AppLanguage,
        depositPercent: Long
    ) -> Unit,
    onAddMember: (uid: String, name: String, email: String, role: MemberRole) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current

    var name by remember(studio) { mutableStateOf(studio.name) }
    var address by remember(studio) { mutableStateOf(studio.address ?: "") }
    var phone by remember(studio) { mutableStateOf(studio.phone ?: "") }
    var email by remember(studio) { mutableStateOf(studio.email ?: "") }
    var currency by remember(studio) { mutableStateOf(studio.currency) }
    var timezone by remember(studio) { mutableStateOf(studio.timezone) }
    var depositStr by remember(studio) { mutableStateOf(studio.defaultDepositPercent.toString()) }
    var showAddMember by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianPrimary,
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium) },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                LuxuryCard {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    LanguageSelectorRow(selected = language, onSelect = onSelectLanguage)
                }
            }

            item {
                LuxuryCard {
                    Text(strings.studioProfileSection, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    StudioTextField(value = name, onValueChange = { name = it }, label = strings.studioNameLabel)
                    Spacer(Modifier.height(10.dp))
                    StudioTextField(value = address, onValueChange = { address = it }, label = strings.studioAddressLabel)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioTextField(value = phone, onValueChange = { phone = it }, label = strings.studioPhoneLabel, modifier = Modifier.weight(1f))
                        StudioTextField(value = depositStr, onValueChange = { depositStr = it.filter { c -> c.isDigit() }.take(3) }, label = strings.defaultDepositLabel, modifier = Modifier.weight(0.75f))
                    }
                    Spacer(Modifier.height(10.dp))
                    StudioTextField(value = email, onValueChange = { email = it }, label = strings.studioEmailLabel)
                    Spacer(Modifier.height(10.dp))
                    StudioTextField(value = timezone, onValueChange = { timezone = it }, label = strings.timezoneLabel)
                    Spacer(Modifier.height(12.dp))
                    Text(strings.currencyLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioCurrency.entries.forEach { c ->
                            val selected = c.code == currency
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { currency = c.code },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) studioColors.goldTint else studioColors.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) studioColors.goldAccent else studioColors.border)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(c.label, color = if (selected) studioColors.goldHighlight else studioColors.textSecondary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GoldPrimaryButton(
                        text = strings.save,
                        loading = busy,
                        onClick = {
                            if (name.trim().length >= 2) {
                                onUpdateStudio(
                                    name, address, phone, email, currency, timezone, language,
                                    (depositStr.toLongOrNull() ?: 25L).coerceIn(0L, 100L)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                LuxuryCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.teamMembersSection, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                        IconButton(onClick = { showAddMember = true }) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = strings.addTeamMember, tint = studioColors.goldAccent)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    members.forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.displayName, style = MaterialTheme.typography.bodyMedium, color = studioColors.textPrimary)
                                m.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = studioColors.textMuted) }
                            }
                            StatusPill(label = m.role, color = studioColors.goldAccent)
                        }
                    }
                }
            }

            item {
                Text(strings.activityAuditTitle, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
            }

            items(activityLogs.take(8), key = { it.id }) { log ->
                LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = studioColors.textPrimary)
                    Text("${log.actorName} • ${log.actionType}", style = MaterialTheme.typography.labelSmall, color = studioColors.textMuted)
                }
            }

            item {
                LuxuryCard {
                    Text(strings.accountSection, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${userProfile?.displayName ?: ""} (${userProfile?.email ?: ""})",
                        style = MaterialTheme.typography.bodySmall,
                        color = studioColors.textSecondary
                    )
                    Text(
                        "UID: ${userProfile?.userId ?: ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = studioColors.textMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    ObsidianOutlinedButton(
                        text = strings.signOut,
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        tint = studioColors.error,
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "sign_out_button"
                    )
                }
            }
        }
    }

    if (showAddMember) {
        var uidInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        var emailInput by remember { mutableStateOf("") }
        var roleInput by remember { mutableStateOf(MemberRole.ARTIST) }
        AlertDialog(
            onDismissRequest = { showAddMember = false },
            containerColor = studioColors.surfaceElevated,
            title = { Text(strings.addTeamMember, color = studioColors.textPrimary) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioTextField(value = uidInput, onValueChange = { uidInput = it }, label = strings.memberUidLabel)
                    StudioTextField(value = nameInput, onValueChange = { nameInput = it }, label = strings.ownerDisplayNameLabel.substringBefore(" /"))
                    StudioTextField(value = emailInput, onValueChange = { emailInput = it }, label = strings.emailLabel)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MemberRole.MANAGER, MemberRole.ARTIST, MemberRole.STAFF).forEach { r ->
                            FilterChip(
                                selected = roleInput == r,
                                onClick = { roleInput = r },
                                label = { Text(r.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (uidInput.isNotBlank() && nameInput.isNotBlank()) {
                        onAddMember(uidInput, nameInput, emailInput, roleInput)
                        showAddMember = false
                    }
                }) {
                    Text(strings.save, color = studioColors.goldAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMember = false }) {
                    Text(strings.cancel, color = studioColors.textSecondary)
                }
            }
        )
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = strings.signOutConfirmTitle,
            body = strings.signOutConfirmBody,
            confirmText = strings.signOut,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }
}
