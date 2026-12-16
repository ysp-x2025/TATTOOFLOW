package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Booking
import com.example.data.Customer
import com.example.data.Payment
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

@Composable
fun CustomersScreen(
    studio: Studio,
    customers: List<Customer>,
    bookings: List<Booking>,
    payments: List<Payment>,
    busy: Boolean,
    openEditorTrigger: Int,
    onSaveCustomer: (
        customerId: String?,
        name: String,
        phone: String,
        email: String?,
        dob: String?,
        notes: String?,
        referenceUris: List<String>
    ) -> Unit,
    onDeleteCustomer: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current

    var query by remember { mutableStateOf("") }
    var onlyBalanceDue by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showEditor by remember(openEditorTrigger) { mutableStateOf(openEditorTrigger > 0) }
    var deleteCandidate by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(customers, bookings, query, onlyBalanceDue) {
        val q = query.trim().lowercase()
        customers.filter { c ->
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.phone.lowercase().contains(q) ||
                (c.email?.lowercase()?.contains(q) == true)
            val hasDue = !onlyBalanceDue || bookings.any { it.customerId == c.id && it.remainingBalance > 0 }
            matchesQuery && hasDue
        }
    }

    Scaffold(
        containerColor = ObsidianPrimary,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCustomer = null; showEditor = true },
                containerColor = studioColors.goldAccent,
                contentColor = ObsidianPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addCustomer)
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
                Text(strings.customersTitle, style = MaterialTheme.typography.headlineLarge, color = studioColors.textPrimary)
            }
            item {
                StudioTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = strings.searchCustomersHint,
                    leadingIcon = Icons.Outlined.Search,
                    testTag = "customer_search_input"
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !onlyBalanceDue,
                        onClick = { onlyBalanceDue = false },
                        label = { Text(strings.filterAll) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                    FilterChip(
                        selected = onlyBalanceDue,
                        onClick = { onlyBalanceDue = !onlyBalanceDue },
                        label = { Text(strings.filterBalanceDue) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = studioColors.goldTint,
                            selectedLabelColor = studioColors.goldHighlight
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LuxuryEmptyState(
                        icon = Icons.Outlined.Person,
                        title = strings.noCustomersYet,
                        actionLabel = strings.addCustomer,
                        onAction = { editingCustomer = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { customer ->
                    LuxuryCard(onClick = { selectedCustomer = customer }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(customer.name, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    customer.phone + (customer.email?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studioColors.textSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    StudioFormatters.formatMoney(customer.totalSpent, studio.currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = studioColors.goldAccent
                                )
                                Text(
                                    "${customer.visitCount} ${strings.visitsLabel}",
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

    selectedCustomer?.let { customer ->
        CustomerDetailSheet(
            studio = studio,
            customer = customer,
            bookings = bookings.filter { it.customerId == customer.id },
            payments = payments.filter { it.customerId == customer.id },
            onEdit = {
                selectedCustomer = null
                editingCustomer = customer
                showEditor = true
            },
            onDelete = {
                selectedCustomer = null
                deleteCandidate = customer
            },
            onDismiss = { selectedCustomer = null }
        )
    }

    if (showEditor) {
        CustomerEditorSheet(
            existing = editingCustomer,
            busy = busy,
            onDismiss = { showEditor = false },
            onSave = { name, phone, email, dob, notes, refs ->
                onSaveCustomer(editingCustomer?.id, name, phone, email, dob, notes, refs)
                showEditor = false
            }
        )
    }

    deleteCandidate?.let { customer ->
        ConfirmActionDialog(
            title = strings.confirmDeleteTitle,
            body = "${strings.confirmDeleteBody} (${customer.name})",
            confirmText = strings.delete,
            onConfirm = {
                onDeleteCustomer(customer.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailSheet(
    studio: Studio,
    customer: Customer,
    bookings: List<Booking>,
    payments: List<Payment>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = studioColors.backgroundSecondary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.headlineMedium, color = studioColors.textPrimary)
                    Text(customer.phone, style = MaterialTheme.typography.bodyMedium, color = studioColors.goldAccent)
                    customer.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = studioColors.textSecondary) }
                    customer.dateOfBirth?.let { Text("${strings.dobOptionalLabel}: $it", style = MaterialTheme.typography.bodySmall, color = studioColors.textMuted) }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = strings.delete, tint = studioColors.error)
                }
            }

            if (!customer.notes.isNullOrBlank()) {
                LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                    Text(strings.notesLabel, style = MaterialTheme.typography.labelMedium, color = studioColors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(customer.notes, style = MaterialTheme.typography.bodyMedium, color = studioColors.textPrimary)
                }
            }

            if (customer.referenceImageUris.isNotEmpty()) {
                Text(strings.referenceImagesLabel, style = MaterialTheme.typography.titleSmall, color = studioColors.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(customer.referenceImageUris) { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = strings.referenceImagesLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }

            Text(strings.tattooHistory, style = MaterialTheme.typography.titleSmall, color = studioColors.textPrimary)
            if (bookings.isEmpty()) {
                Text(strings.noBookingsYet, style = MaterialTheme.typography.bodySmall, color = studioColors.textMuted)
            } else {
                bookings.forEach { b ->
                    LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(b.tattooTitle, style = MaterialTheme.typography.titleSmall, color = studioColors.textPrimary)
                            BookingStatusBadge(b.statusEnum())
                        }
                        Text(
                            "${b.artistName} • ${b.placement} • ${StudioFormatters.formatDate(b.startEpochMillis, studio.timezone, language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = studioColors.textSecondary
                        )
                    }
                }
            }

            Text(strings.paymentHistory, style = MaterialTheme.typography.titleSmall, color = studioColors.textPrimary)
            if (payments.isEmpty()) {
                Text(strings.noPaymentsYet, style = MaterialTheme.typography.bodySmall, color = studioColors.textMuted)
            } else {
                payments.forEach { p ->
                    LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${p.paymentType} • ${p.paymentMethod}", style = MaterialTheme.typography.bodyMedium, color = studioColors.textPrimary)
                            Text(
                                StudioFormatters.formatMoney(p.amount, studio.currency),
                                style = MaterialTheme.typography.titleSmall,
                                color = studioColors.success
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ObsidianOutlinedButton(text = strings.close, onClick = onDismiss, modifier = Modifier.weight(1f))
                GoldPrimaryButton(text = strings.edit, onClick = onEdit, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerEditorSheet(
    existing: Customer?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        phone: String,
        email: String?,
        dob: String?,
        notes: String?,
        referenceUris: List<String>
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var dob by remember { mutableStateOf(existing?.dateOfBirth ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var refUris by remember { mutableStateOf(existing?.referenceImageUris ?: emptyList()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && refUris.size < 10) {
            refUris = refUris + uri.toString()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = studioColors.backgroundSecondary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) strings.addCustomer else strings.edit,
                style = MaterialTheme.typography.headlineMedium,
                color = studioColors.textPrimary
            )
            StudioTextField(value = name, onValueChange = { name = it; errorText = null }, label = strings.ownerDisplayNameLabel.substringBefore(" /").ifBlank { "Name" }, testTag = "customer_name_input")
            StudioTextField(value = phone, onValueChange = { phone = it; errorText = null }, label = strings.phoneLabel, testTag = "customer_phone_input")
            StudioTextField(value = email, onValueChange = { email = it }, label = strings.emailLabel)
            StudioTextField(value = dob, onValueChange = { dob = it }, label = strings.dobOptionalLabel, placeholder = "YYYY-MM-DD")
            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel, singleLine = false)

            ObsidianOutlinedButton(
                text = strings.addPhoto,
                icon = Icons.Outlined.AddPhotoAlternate,
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (refUris.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(refUris) { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = strings.referenceImagesLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    if (name.isBlank() || phone.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    onSave(name, phone, email, dob, notes, refUris)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_customer_button"
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
