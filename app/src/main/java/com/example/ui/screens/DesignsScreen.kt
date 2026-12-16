package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Booking
import com.example.data.Customer
import com.example.data.Design
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.components.ObsidianOutlinedButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioTextField
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.ObsidianPrimary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DesignsScreen(
    designs: List<Design>,
    customers: List<Customer>,
    bookings: List<Booking>,
    busy: Boolean,
    openEditorTrigger: Int,
    onBack: () -> Unit,
    onToggleFavorite: (Design) -> Unit,
    onDeleteDesign: (String) -> Unit,
    onSaveDesign: (
        designId: String?,
        title: String,
        category: String,
        tags: List<String>,
        notes: String?,
        imageUri: String?,
        favorite: Boolean,
        linkedBookingId: String?,
        linkedCustomerId: String?
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current

    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var editingDesign by remember { mutableStateOf<Design?>(null) }
    var showEditor by remember(openEditorTrigger) { mutableStateOf(openEditorTrigger > 0) }

    val categories = remember(designs) {
        designs.map { it.category }.distinct().sorted()
    }

    val filtered = remember(designs, query, onlyFavorites, selectedCategory) {
        val q = query.trim().lowercase()
        designs.filter { d ->
            val matchFav = !onlyFavorites || d.favorite
            val matchCat = selectedCategory == null || d.category == selectedCategory
            val matchQ = q.isEmpty() ||
                d.title.lowercase().contains(q) ||
                d.category.lowercase().contains(q) ||
                d.tags.any { it.lowercase().contains(q) }
            matchFav && matchCat && matchQ
        }
    }

    Scaffold(
        containerColor = ObsidianPrimary,
        topBar = {
            TopAppBar(
                title = { Text(strings.designsTitle, style = MaterialTheme.typography.headlineMedium) },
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
                onClick = { editingDesign = null; showEditor = true },
                containerColor = studioColors.goldAccent,
                contentColor = ObsidianPrimary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = strings.addDesign)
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
            item {
                StudioTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = strings.searchDesignsHint,
                    leadingIcon = Icons.Outlined.Search
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = onlyFavorites,
                            onClick = { onlyFavorites = !onlyFavorites },
                            label = { Text(strings.favoritesOnly) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioColors.goldTint,
                                selectedLabelColor = studioColors.goldHighlight
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LuxuryCard {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_designs),
                            contentDescription = strings.designsTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(strings.noDesignsYet, style = MaterialTheme.typography.bodyMedium, color = studioColors.textSecondary)
                        Spacer(Modifier.height(14.dp))
                        GoldPrimaryButton(
                            text = strings.addDesign,
                            onClick = { editingDesign = null; showEditor = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { design ->
                    LuxuryCard(onClick = { editingDesign = design; showEditor = true }) {
                        if (!design.imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = design.imageUri,
                                contentDescription = design.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(design.title, style = MaterialTheme.typography.titleMedium, color = studioColors.textPrimary)
                                Text(design.category, style = MaterialTheme.typography.bodySmall, color = studioColors.goldAccent)
                            }
                            Row {
                                IconButton(onClick = { onToggleFavorite(design) }) {
                                    Icon(
                                        imageVector = if (design.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = strings.favoritesOnly,
                                        tint = if (design.favorite) studioColors.goldAccent else studioColors.textMuted
                                    )
                                }
                                IconButton(onClick = { onDeleteDesign(design.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = strings.delete, tint = studioColors.textMuted)
                                }
                            }
                        }
                        if (design.tags.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                design.tags.forEach { tag ->
                                    StatusPill(label = "#$tag", color = studioColors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        DesignEditorSheet(
            existing = editingDesign,
            customers = customers,
            bookings = bookings,
            busy = busy,
            onDismiss = { showEditor = false },
            onSave = { title, cat, tags, notes, uri, fav, bookingId, custId ->
                onSaveDesign(editingDesign?.id, title, cat, tags, notes, uri, fav, bookingId, custId)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DesignEditorSheet(
    existing: Design?,
    customers: List<Customer>,
    bookings: List<Booking>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>, String?, String?, Boolean, String?, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val studioColors = LocalStudioColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(existing?.title ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Fine Line") }
    var tagsStr by remember { mutableStateOf(existing?.tags?.joinToString(", ") ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var imageUri by remember { mutableStateOf(existing?.imageUri) }
    var linkedCustomerId by remember { mutableStateOf(existing?.linkedCustomerId) }
    var linkedBookingId by remember { mutableStateOf(existing?.linkedBookingId) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = studioColors.backgroundSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.addDesign, style = MaterialTheme.typography.headlineMedium, color = studioColors.textPrimary)
            StudioTextField(value = title, onValueChange = { title = it; errorText = null }, label = strings.designTitleLabel)
            StudioTextField(value = category, onValueChange = { category = it }, label = strings.categoryLabel)
            StudioTextField(value = tagsStr, onValueChange = { tagsStr = it }, label = strings.tagsCommaLabel)
            StudioTextField(value = notes, onValueChange = { notes = it }, label = strings.notesLabel, singleLine = false)

            ObsidianOutlinedButton(
                text = strings.addPhoto,
                icon = Icons.Outlined.AddPhotoAlternate,
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth()
            )
            if (!imageUri.isNullOrBlank()) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            if (customers.isNotEmpty()) {
                Text(strings.linkCustomerOptional, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    customers.take(6).forEach { c ->
                        FilterChip(
                            selected = linkedCustomerId == c.id,
                            onClick = { linkedCustomerId = if (linkedCustomerId == c.id) null else c.id },
                            label = { Text(c.name) }
                        )
                    }
                }
            }

            if (bookings.isNotEmpty()) {
                Text(strings.linkBookingOptional, style = MaterialTheme.typography.labelLarge, color = studioColors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bookings.take(6).forEach { b ->
                        FilterChip(
                            selected = linkedBookingId == b.id,
                            onClick = { linkedBookingId = if (linkedBookingId == b.id) null else b.id },
                            label = { Text(b.tattooTitle) }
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
                    if (title.isBlank()) {
                        errorText = strings.requiredFieldsError
                        return@GoldPrimaryButton
                    }
                    val tags = tagsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    onSave(title, category, tags, notes, imageUri, existing?.favorite ?: false, linkedBookingId, linkedCustomerId)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
