package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.StudioCurrency
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LuxuryCard
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    defaultOwnerName: String,
    defaultEmail: String,
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    busy: Boolean,
    errorMessage: String?,
    onCreateStudio: (
        studioName: String,
        ownerName: String,
        specialty: String,
        address: String,
        phone: String,
        email: String,
        currency: String,
        timezone: String,
        language: AppLanguage,
        depositPercent: Long
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current

    var studioName by remember { mutableStateOf("") }
    var ownerName by remember(defaultOwnerName) { mutableStateOf(defaultOwnerName) }
    var specialty by remember { mutableStateOf("Fine Line & Blackwork") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var studioEmail by remember(defaultEmail) { mutableStateOf(defaultEmail) }
    var currency by remember { mutableStateOf("USD") }
    var timezone by remember { mutableStateOf(TimeZone.getDefault().id) }
    var depositStr by remember { mutableStateOf("25") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val timezones = remember {
        listOf("UTC", "Asia/Bangkok", "Asia/Yangon", "Asia/Singapore", "America/Los_Angeles", "America/New_York", "Europe/London")
            .let { base -> if (base.contains(TimeZone.getDefault().id)) base else listOf(TimeZone.getDefault().id) + base }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianPrimary)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 580.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = studioColors.goldAccent
                    )
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = strings.signOut,
                            tint = studioColors.textSecondary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.createStudioTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = studioColors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.createStudioSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = studioColors.textSecondary
                )
                Spacer(Modifier.height(18.dp))

                LuxuryCard {
                    Text(strings.languageLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    LanguageSelectorRow(selected = selectedLanguage, onSelect = onSelectLanguage)

                    Spacer(Modifier.height(16.dp))
                    StudioTextField(
                        value = studioName,
                        onValueChange = { studioName = it; validationError = null },
                        label = strings.studioNameLabel,
                        placeholder = "Obsidian Ink Atelier",
                        testTag = "onboarding_studio_name"
                    )
                    Spacer(Modifier.height(12.dp))
                    StudioTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it; validationError = null },
                        label = strings.ownerDisplayNameLabel,
                        testTag = "onboarding_owner_name"
                    )
                    Spacer(Modifier.height(12.dp))
                    StudioTextField(
                        value = specialty,
                        onValueChange = { specialty = it },
                        label = strings.artistSpecialtyLabel
                    )
                    Spacer(Modifier.height(12.dp))
                    StudioTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = strings.studioAddressLabel
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = strings.studioPhoneLabel,
                            modifier = Modifier.weight(1f)
                        )
                        StudioTextField(
                            value = depositStr,
                            onValueChange = { depositStr = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = strings.defaultDepositLabel,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    StudioTextField(
                        value = studioEmail,
                        onValueChange = { studioEmail = it },
                        label = strings.studioEmailLabel
                    )

                    Spacer(Modifier.height(16.dp))
                    Text(strings.currencyLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioCurrency.entries.forEach { item ->
                            val selected = item.code == currency
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { currency = item.code },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) studioColors.goldTint else studioColors.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) studioColors.goldAccent else studioColors.border)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        item.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) studioColors.goldHighlight else studioColors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(strings.timezoneLabel, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timezones.forEach { tz ->
                            val selected = tz == timezone
                            Surface(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { timezone = tz },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) studioColors.goldTint else studioColors.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) studioColors.goldAccent else studioColors.border)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        tz,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) studioColors.goldHighlight else studioColors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    val activeErr = validationError ?: errorMessage
                    if (!activeErr.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(activeErr, style = MaterialTheme.typography.bodySmall, color = studioColors.error)
                    }

                    Spacer(Modifier.height(20.dp))
                    GoldPrimaryButton(
                        text = strings.launchStudioAction,
                        loading = busy,
                        onClick = {
                            if (studioName.trim().length < 2 || ownerName.trim().isEmpty()) {
                                validationError = strings.requiredFieldsError
                                return@GoldPrimaryButton
                            }
                            onCreateStudio(
                                studioName,
                                ownerName,
                                specialty,
                                address,
                                phone,
                                studioEmail,
                                currency,
                                timezone,
                                selectedLanguage,
                                (depositStr.toLongOrNull() ?: 25L).coerceIn(0L, 100L)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("launch_studio_button")
                    )
                }
            }
        }
    }
}
