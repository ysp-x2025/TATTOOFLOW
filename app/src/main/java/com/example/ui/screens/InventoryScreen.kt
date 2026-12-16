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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.data.InventoryItem
import com.example.data.InventoryTransaction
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
fun InventoryScreen(
    studio: Studio,
    items: List<InventoryItem>,
    transactions: List<InventoryTransaction>,
    busy: Boolean,
    onBack: () -> Unit,
    onSaveItem: (
        itemId: String?,
        name: String,
        category: String,
        quantity: Long,
        minStockAlert: Long,
        unit: String,
        unitCost: Double,
        supplier: String?,
        notes: String?
    ) -> Unit,
    onAdjustStock: (InventoryItem, Long, String) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current

    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var adjustCandidate by remember { mutableStateOf<InventoryItem?>(null) }

    val lowStockItems = remember(items) { items.filter { it.lowStock } }

    Scaffold(
        containerColor = ObsidianPrimary,
        topBar = {
            TopAppBar(
                title = { Text(strings.inventoryTitle, style = MaterialTheme.typography.headlineMedium) },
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
                onClick = { editingItem = null; showEditor = true },
                containerColor = studioColors.goldAccent,
                contentColor = ObsidianPrimary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addInventoryItem)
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
            if (lowStockItems.isNotEmpty()) {
                item {
                    LuxuryCard(borderColor = studioColors.warning.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = studioColors.warning)
                            Text(
                                "${strings.lowStockAlert}: ${lowStockItems.joinToString { it.name }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = studioColors.warning
                            )
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    LuxuryEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = strings.noInventoryYet,
                        actionLabel = strings.addInventoryItem,
                        onAction = { editingItem = null; showEditor = true }
                    )
                }
            } else {
                items(items, key = { it.id }) { item ->
                    LuxuryCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                Text(
                                    "${item.category} • ${StudioFormatters.formatMoney(item.unitCost, studio.currency)} / ${item.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = studioColors.textSecondary
                                )
                            }
                            if (item.lowStock) {
                                StatusPill(label = strings.lowStockAlert, color = studioColors.warning)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${strings.quantityLabel}: ${item.quantity} ${item.unit}",
                                style = MaterialTheme.typography.titleSmall,
                                color = studioColors.goldAccent
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ObsidianOutlinedButton(
                                    text = strings.adjustStock,
                                    onClick = { adjustCandidate = item }
                                )
                                IconButton(onClick = { onDeleteItem(item.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = strings.delete, tint = studioColors.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            if (transactions.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(strings.stockHistory, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                }
                items(transactions.take(10), key = { it.id }) { tx ->
                    LuxuryCard(contentPadding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.itemName, style = MaterialTheme.typography.titleSmall, color = studioColors.textPrimary)
                                Text(tx.reason, style = MaterialTheme.typography.bodySmall, color = studioColors.textSecondary)
                            }
                            Text(
                                text = (if (tx.delta > 0) "+${tx.delta}" else "${tx.delta}") + " (${tx.resultingQuantity})",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (tx.delta > 0) studioColors.success else studioColors.warning
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        InventoryEditorSheet(
            studio = studio,
            existing = editingItem,
            busy = busy,
            onDismiss = { showEditor = false },
            onSave = { name, cat, qty, minAlert, unit, cost, supplier, notes ->
                onSaveItem(editingItem?.id, name, cat, qty, minAlert, unit, cost, supplier, notes)
                showEditor = false
            }
        )
    }

    adjustCandidate?.let { item ->
        AdjustStockDialog(
            item = item,
            onDismiss = { adjustCandidate = null },
            onConfirm = { delta, reason ->
                onAdjustStock(item, delta, reason)
                adjustCandidate = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InventoryEditorSheet(
    studio: Studio,
    existing: InventoryItem?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long, String, Double, String?, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Needles & Cartridges") }
    var qtyStr by remember { mutableStateOf((existing?.quantity ?: 10L).toString()) }
    var minStr by remember { mutableStateOf((existing?.minStockAlert ?: 5L).toString()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "box") }
    var costStr by remember { mutableStateOf((existing?.unitCost ?: 0.0).toString()) }
    var supplier by remember { mutableStateOf(existing?.supplier ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = studioColors.backgroundSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.addInventoryItem, style = MaterialTheme.typography.headlineMedium, color = studioColors.textPrimary)
            StudioTextField(value = name, onValueChange = { name = it; errorText = null }, label = strings.studioNameLabel.substringBefore(" "))
            StudioTextField(value = category, onValueChange = { category = it }, label = strings.categoryLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(value = qtyStr, onValueChange = { qtyStr = it.filter { c -> c.isDigit() } }, label = strings.quantityLabel, modifier = Modifier.weight(1f))
                StudioTextField(value = minStr, onValueChange = { minStr = it.filter { c -> c.isDigit() } }, label = strings.minAlertLabel, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(value = unit, onValueChange = { unit = it }, label = strings.unitLabel, modifier = Modifier.weight(1f))
                StudioTextField(value = costStr, onValueChange = { costStr = it }, label = "${strings.unitCostLabel} (${studio.currency})", modifier = Modifier.weight(1f))
            }
            StudioTextField(value = supplier, onValueChange = { supplier = it }, label = strings.supplierLabel)
            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel)

            if (!errorText.isNullOrBlank()) {
                Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = studioColors.error)
            }

            GoldPrimaryButton(
                text = strings.save,
                loading = busy,
                onClick = {
                    if (name.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    onSave(
                        name, category, qtyStr.toLongOrNull() ?: 0L,
                        minStr.toLongOrNull() ?: 5L, unit, costStr.toDoubleOrNull() ?: 0.0,
                        supplier, notes
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AdjustStockDialog(
    item: InventoryItem,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    var deltaStr by remember { mutableStateOf("-1") }
    var reason by remember { mutableStateOf("Session consumption") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = studioColors.surfaceElevated,
        title = { Text("${strings.adjustStock}: ${item.name}", color = studioColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioTextField(value = deltaStr, onValueChange = { deltaStr = it }, label = strings.deltaLabel)
                StudioTextField(value = reason, onValueChange = { reason = it }, label = strings.reasonLabel)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val delta = deltaStr.toLongOrNull() ?: 0L
                if (delta != 0L) onConfirm(delta, reason)
            }) {
                Text(strings.save, color = studioColors.goldAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = studioColors.textSecondary)
            }
        }
    )
}
