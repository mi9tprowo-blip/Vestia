package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.ui.components.VestiaConfirmDeleteDialog
import com.example.ui.util.loadBitmapFromUriAsync
import kotlinx.coroutines.launch
import com.example.model.BatchImportProgress
import com.example.model.DailyLookRecommendation
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.UiState
import com.example.model.WeatherSnapshot
import com.example.ui.components.CutoutEraserDialog
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

private enum class WardrobeFilter(val labelIt: String) {
    ALL("Tutti"),
    TOP("Top"),
    BOTTOM("Bottom"),
    OUTERWEAR("Capospalla"),
    SHOES("Calzature"),
    ACCESSORIES("Accessori"),
    RESTING("In Riposo"),
    LAUNDRY("Lavanderia"),
    ARCHIVE("Archivio")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardrobeScreen(
    garmentsState: UiState<List<Garment>>,
    weather: WeatherSnapshot,
    dailyLook: DailyLookRecommendation?,
    onRefreshWeather: () -> Unit,
    onOpenAddGarment: () -> Unit,
    onSeedCapsule: () -> Unit,
    onWearGarment: (Garment) -> Unit,
    onWearDailyLook: (DailyLookRecommendation) -> Unit,
    onOpenDailyLookInFitting: () -> Unit,
    onToggleArchive: (Garment) -> Unit,
    onDeleteGarment: (Garment) -> Unit,
    onEditGarment: (Garment) -> Unit = {},
    onAddGarmentToFitting: (Garment) -> Unit,
    onUpdateGarmentPhoto: (garmentId: String, photoUri: String, bitmap: Bitmap?, statusNote: String) -> Unit,
    onUpdateGarmentTags: (garmentId: String, styleTags: List<String>) -> Unit,
    batchImportProgress: BatchImportProgress?,
    calendarEntriesCount: Int,
    onBatchImportPhotos: (List<Uri>) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPackingCapsule: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onToggleLaundry: (Garment) -> Unit,
    onSaveEditedCutout: (garmentId: String, Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFilter by rememberSaveable { mutableStateOf(WardrobeFilter.ALL) }
    var selectedStyleTag by rememberSaveable { mutableStateOf<GarmentStyleTag?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var inspectedGarment by remember { mutableStateOf<Garment?>(null) }
    var erasingGarment by remember { mutableStateOf<Garment?>(null) }
    var pendingDeleteGarment by remember { mutableStateOf<Garment?>(null) }
    var cutoutProcessing by remember { mutableStateOf(false) }
    var photoDecodeError by remember { mutableStateOf<String?>(null) }

    pendingDeleteGarment?.let { target ->
        VestiaConfirmDeleteDialog(
            title = "Eliminare questo capo?",
            message = "\"${target.name}\" e la relativa foto locale verranno rimossi definitivamente.",
            onConfirm = {
                onDeleteGarment(target)
                pendingDeleteGarment = null
                inspectedGarment = null
            },
            onDismiss = { pendingDeleteGarment = null }
        )
    }

    val batchPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onBatchImportPhotos(uris)
        }
    }

    val cutoutPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = inspectedGarment ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                cutoutProcessing = true
                photoDecodeError = null
                val bitmap = loadBitmapFromUriAsync(context, uri)
                if (bitmap != null) {
                    val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                    val finalUri = result.cutoutUri.toString()
                    onUpdateGarmentPhoto(target.id, finalUri, bitmap, result.statusNote)
                    inspectedGarment = target.copy(photoUri = finalUri)
                } else {
                    photoDecodeError = "Impossibile leggere la foto selezionata."
                }
                cutoutProcessing = false
            }
        }
    }

    when (garmentsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary, strokeWidth = 2.dp)
                    Text(
                        text = "CARICAMENTO GUARDAROBA...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Errore Caricamento Armadio",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = garmentsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val allGarments = garmentsState.data
            val restingCount = remember(allGarments) {
                allGarments.count { !it.archived && !it.inLaundry && AtelierCareEngine.isResting(it) }
            }
            val laundryCount = remember(allGarments) {
                allGarments.count { !it.archived && it.inLaundry }
            }

            val filteredGarments = remember(allGarments, selectedFilter, selectedStyleTag, searchQuery) {
                val byPrimary = when (selectedFilter) {
                    WardrobeFilter.ALL -> allGarments.filter { !it.archived }
                    WardrobeFilter.ARCHIVE -> allGarments.filter { it.archived }
                    WardrobeFilter.LAUNDRY -> allGarments.filter { !it.archived && it.inLaundry }
                    WardrobeFilter.RESTING -> allGarments.filter {
                        !it.archived && !it.inLaundry && AtelierCareEngine.isResting(it)
                    }
                    WardrobeFilter.TOP -> allGarments.filter { !it.archived && it.category == GarmentCategory.TOP.name }
                    WardrobeFilter.BOTTOM -> allGarments.filter { !it.archived && it.category == GarmentCategory.BOTTOM.name }
                    WardrobeFilter.OUTERWEAR -> allGarments.filter { !it.archived && it.category == GarmentCategory.OUTERWEAR.name }
                    WardrobeFilter.SHOES -> allGarments.filter { !it.archived && it.category == GarmentCategory.SHOES.name }
                    WardrobeFilter.ACCESSORIES -> allGarments.filter { !it.archived && it.category == GarmentCategory.ACCESSORIES.name }
                }
                val activeTag = selectedStyleTag
                val byTag = if (activeTag == null) {
                    byPrimary
                } else {
                    byPrimary.filter { g ->
                        g.styleTags.any { GarmentStyleTag.fromRaw(it) == activeTag }
                    }
                }
                val q = searchQuery.trim()
                if (q.isEmpty()) {
                    byTag
                } else {
                    byTag.filter { g ->
                        g.name.contains(q, ignoreCase = true) ||
                            g.brand.contains(q, ignoreCase = true) ||
                            g.fabric.contains(q, ignoreCase = true) ||
                            g.colorName.contains(q, ignoreCase = true) ||
                            g.subcategory.contains(q, ignoreCase = true) ||
                            g.styleTags.any { GarmentStyleTag.displayLabel(it).contains(q, ignoreCase = true) }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Look Editorial Card + Live Weather
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DailyLookEditorialCard(
                        weather = weather,
                        dailyLook = dailyLook,
                        totalActive = allGarments.count { !it.archived },
                        restingCount = restingCount,
                        onRefreshWeather = onRefreshWeather,
                        onWearDailyLook = onWearDailyLook,
                        onTryInFitting = onOpenDailyLookInFitting
                    )
                }

                // Atelier Quick Tools Strip: Batch Import, Calendar, Travel Capsule, Analytics
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AtelierQuickToolsRow(
                        calendarCount = calendarEntriesCount,
                        isBatchImporting = batchImportProgress != null,
                        onBatchImport = {
                            batchPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenCalendar = onOpenCalendar,
                        onOpenPacking = onOpenPackingCapsule,
                        onOpenAnalytics = onOpenAnalytics
                    )
                }

                // Live Batch Multi-Photo Import Progress Banner
                if (batchImportProgress != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BatchImportProgressCard(progress = batchImportProgress)
                    }
                }

                if (photoDecodeError != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "wardrobe_photo_error") {
                        Text(
                            text = photoDecodeError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Live Search Bar for 100+ item wardrobes
                if (allGarments.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "wardrobe_search_bar") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    "Cerca per nome, brand, tessuto, colore...",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Cerca nel guardaroba",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Cancella ricerca",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wardrobe_search_input")
                        )
                    }
                }

                // Category & Care Filter Ribbon
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WardrobeFilter.entries.forEach { filter ->
                            val selected = selectedFilter == filter
                            val label = when {
                                filter == WardrobeFilter.RESTING && restingCount > 0 -> "${filter.labelIt} ($restingCount)"
                                filter == WardrobeFilter.LAUNDRY && laundryCount > 0 -> "${filter.labelIt} ($laundryCount)"
                                else -> filter.labelIt
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = PaleGoldHairline,
                                    selectedBorderColor = ArchitecturalInk
                                ),
                                modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                // ML Style & Season Tag Filter Ribbon (Formal, Casual, Winter, Summer, etc.)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GarmentStyleTag.entries.forEach { tag ->
                            val selected = selectedStyleTag == tag
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedStyleTag = if (selected) null else tag
                                },
                                label = {
                                    Text(
                                        text = tag.labelIt.uppercase(),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TuscanBronze,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = OpticalWhite,
                                    labelColor = TuscanBronze
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = PaleGoldHairline,
                                    selectedBorderColor = TuscanBronze
                                ),
                                modifier = Modifier.testTag("tag_filter_${tag.name.lowercase()}")
                            )
                        }
                    }
                }

                if (allGarments.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyWardrobeCard(
                            onAddGarment = onOpenAddGarment,
                            onSeedCapsule = onSeedCapsule
                        )
                    }
                } else if (filteredGarments.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = WarmAlabaster,
                            border = BorderStroke(1.dp, PaleGoldHairline)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Nessun capo in questa sezione",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Cambi filtro o cataloghi un nuovo capo nell'atelier.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredGarments, key = { it.id }) { garment ->
                        GarmentAtelierCard(
                            garment = garment,
                            onClick = { inspectedGarment = garment }
                        )
                    }
                }
            }
        }
    }

    // Garment Detail Modal Sheet
    val currentInspected = inspectedGarment
    if (currentInspected != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectedGarment = null },
            sheetState = sheetState,
            containerColor = OpticalWhite
        ) {
            val liveGarment = ((garmentsState as? UiState.Success)?.data
                ?.firstOrNull { it.id == currentInspected.id }) ?: currentInspected
            GarmentDetailSheetContent(
                garment = liveGarment,
                isCuttingOutPhoto = cutoutProcessing,
                onAttachCutoutPhoto = {
                    cutoutPhotoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onOpenCutoutEraser = {
                    erasingGarment = liveGarment
                },
                onToggleLaundry = {
                    onToggleLaundry(liveGarment)
                    inspectedGarment = liveGarment.copy(inLaundry = !liveGarment.inLaundry)
                },
                onToggleTag = { tagName ->
                    val currentTags = liveGarment.styleTags
                    val updated = if (currentTags.contains(tagName)) {
                        currentTags - tagName
                    } else {
                        (currentTags + tagName).distinct().take(8)
                    }
                    onUpdateGarmentTags(liveGarment.id, updated)
                    inspectedGarment = liveGarment.copy(styleTags = updated)
                },
                onWearToday = {
                    onWearGarment(liveGarment)
                    inspectedGarment = null
                },
                onAddToFitting = {
                    onAddGarmentToFitting(liveGarment)
                    inspectedGarment = null
                },
                onToggleArchive = {
                    onToggleArchive(liveGarment)
                    inspectedGarment = null
                },
                onEdit = {
                    inspectedGarment = null
                    onEditGarment(liveGarment)
                },
                onDelete = {
                    pendingDeleteGarment = liveGarment
                }
            )
        }
    }

    // Manual Touch Cutout Eraser Full-Screen Dialog
    val eraserTarget = erasingGarment
    val eraserUri = eraserTarget?.photoUri
    if (eraserTarget != null && !eraserUri.isNullOrBlank()) {
        CutoutEraserDialog(
            photoUri = eraserUri,
            garmentName = eraserTarget.name,
            onDismiss = { erasingGarment = null },
            onSaveEditedBitmap = { editedBitmap ->
                onSaveEditedCutout(eraserTarget.id, editedBitmap)
                erasingGarment = null
                inspectedGarment = null
            }
        )
    }
}

@Composable
private fun DailyLookEditorialCard(
    weather: WeatherSnapshot,
    dailyLook: DailyLookRecommendation?,
    totalActive: Int,
    restingCount: Int,
    onRefreshWeather: () -> Unit,
    onWearDailyLook: (DailyLookRecommendation) -> Unit,
    onTryInFitting: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_look_card"),
        shape = RoundedCornerShape(8.dp),
        color = ChampagneMist,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "LOOK DEL GIORNO",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = dailyLook?.title ?: "Atelier in Attesa",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WbSunny,
                        contentDescription = "Meteo",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${weather.city} ${kotlin.math.round(weather.temperatureC).toInt()}°C",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onRefreshWeather,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Aggiorna meteo",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = "${weather.conditionDescription}. ${weather.thermalAdvice}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (dailyLook != null) {
                HorizontalDivider(color = PaleGoldHairline, thickness = 0.8.dp)

                // Color & Garment Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dailyLook.garments.forEach { garment ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = OpticalWhite,
                            border = BorderStroke(1.dp, PaleGoldHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                        .border(0.6.dp, PaleGoldHairline, CircleShape)
                                )
                                Text(
                                    text = garment.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ARMONIA CIEDE2000: ${dailyLook.harmonyScore}% (${dailyLook.harmonyType})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuscanBronze
                    )
                    Text(
                        text = "$totalActive CAPI  |  $restingCount IN RIPOSO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onWearDailyLook(dailyLook) },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchitecturalInk,
                            contentColor = OpticalWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wear_daily_look_button")
                    ) {
                        Text(
                            text = "INDOSSA OGGI",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onTryInFitting,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, TuscanBronze),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_daily_in_fitting_button")
                    ) {
                        Text(
                            text = "CAMERINO",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArchitecturalInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GarmentAtelierCard(
    garment: Garment,
    onClick: () -> Unit
) {
    val swatchColor = remember(garment.colorHex) {
        ColorHarmonyEngine.parseHexColor(garment.colorHex)
    }
    val restHours = remember(garment.lastWornAt, garment.fabric) {
        AtelierCareEngine.restHoursRemaining(garment)
    }
    val categoryLabel = GarmentCategory.fromRaw(garment.category).labelIt.uppercase()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("garment_card_${garment.id}"),
        shape = RoundedCornerShape(6.dp),
        color = OpticalWhite,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column {
            // Visual swatch or garment photograph
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .background(WarmAlabaster),
                contentAlignment = Alignment.Center
            ) {
                if (!garment.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = garment.photoUri,
                        contentDescription = garment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                } else {
                    // Architectural Fabric Swatch Block
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.5.dp, ChampagneGold, CircleShape)
                        )
                        Text(
                            text = garment.colorName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Category tag top-left
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(3.dp),
                    color = OpticalWhite.copy(alpha = 0.92f),
                    border = BorderStroke(0.6.dp, PaleGoldHairline)
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ArchitecturalInk,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Laundry or Atelier Care Fiber Rest Badge top-right
                if (garment.inLaundry) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(3.dp),
                        color = CoutureCrimson
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalLaundryService,
                                contentDescription = "In lavanderia",
                                tint = OpticalWhite,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "LAVANDERIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalWhite
                            )
                        }
                    }
                } else if (restHours > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(3.dp),
                        color = ArchitecturalInk
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = "In riposo",
                                tint = ChampagneGold,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${restHours}H",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = garment.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = ArchitecturalInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = garment.fabric,
                    style = EditorialItalicStyle,
                    color = TuscanBronze,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (garment.styleTags.isNotEmpty()) {
                    Text(
                        text = garment.styleTags.take(3).joinToString(" · ") {
                            GarmentStyleTag.displayLabel(it).uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TuscanBronze,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FORM. ${garment.formality}/10",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "INDOSSATO ${garment.wearCount}X",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyWardrobeCard(
    onAddGarment: () -> Unit,
    onSeedCapsule: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = OpticalWhite,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Checkroom,
                contentDescription = null,
                tint = TuscanBronze,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Il Suo Armadio è Pronto",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Cataloghi il suo primo capo con il riconoscimento fotografico automatico oppure carichi una capsula sartoriale dimostrativa per esplorare Camerino, armonia cromatica e cura delle fibre.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAddGarment,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArchitecturalInk,
                    contentColor = OpticalWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_add_garment_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("CATALOGA PRIMO CAPO", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onSeedCapsule,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, TuscanBronze),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("seed_capsule_button")
            ) {
                Text(
                    text = "CARICA CAPSULA DIMOSTRATIVA (6 CAPI)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArchitecturalInk
                )
            }
        }
    }
}

@Composable
private fun GarmentDetailSheetContent(
    garment: Garment,
    isCuttingOutPhoto: Boolean,
    onAttachCutoutPhoto: () -> Unit,
    onOpenCutoutEraser: () -> Unit,
    onToggleLaundry: () -> Unit,
    onToggleTag: (String) -> Unit,
    onWearToday: () -> Unit,
    onAddToFitting: () -> Unit,
    onToggleArchive: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit
) {
    val restHours = AtelierCareEngine.restHoursRemaining(garment)
    val requiredRest = AtelierCareEngine.requiredRestHours(garment.fabric)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!garment.photoUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(WarmAlabaster)
                        .border(1.dp, ChampagneGold, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = garment.photoUri,
                        contentDescription = garment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                        .border(1.5.dp, ChampagneGold, CircleShape)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = garment.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ArchitecturalInk
                )
                if (garment.brand.isNotBlank()) {
                    Text(
                        text = garment.brand,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(color = PaleGoldHairline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DetailMetric("FIBRA", garment.fabric)
            DetailMetric("COLORE", garment.colorName)
            DetailMetric("FORMALITA", "${garment.formality} / 10")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DetailMetric("STAGIONE", GarmentSeason.fromRaw(garment.season).labelIt)
            DetailMetric("PESO TERMICO", "${garment.thermalWeight} / 5")
            DetailMetric("UTILIZZI", "${garment.wearCount}")
        }

        // ML Style & Season Tags (interactive chips)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "TAG STILE E STAGIONE (ML)",
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GarmentStyleTag.entries.forEach { tag ->
                    val selected = garment.styleTags.contains(tag.name)
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleTag(tag.name) },
                        label = { Text(tag.labelIt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TuscanBronze,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        )
                    )
                }
            }
        }

        if (requiredRest > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                color = if (restHours > 0) ChampagneMist else AtelierSage.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, if (restHours > 0) ChampagneGold else AtelierSage.copy(alpha = 0.35f))
            ) {
                Text(
                    text = if (restHours > 0) {
                        "Atelier Care attivo: fibra nobile in riposo rigenerativo per altre $restHours ore."
                    } else {
                        "Atelier Care: fibra nobile (${requiredRest}h di riposo consigliate dopo l'uso) pronta."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ArchitecturalInk,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (garment.careGuide.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("CURA SARTORIALE", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
                Text(garment.careGuide, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (garment.editorialNotes.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("NOTE EDITORIALI", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
                Text(garment.editorialNotes, style = EditorialItalicStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        OutlinedButton(
            onClick = onAttachCutoutPhoto,
            enabled = !isCuttingOutPhoto,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, ChampagneGold),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_cutout_photo_button")
        ) {
            if (isCuttingOutPhoto) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = TuscanBronze,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("SCONTORNO ML KIT...", style = MaterialTheme.typography.labelMedium, color = ArchitecturalInk)
            } else {
                Icon(
                    imageVector = Icons.Outlined.ContentCut,
                    contentDescription = null,
                    tint = TuscanBronze,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (garment.photoUri.isNullOrBlank()) {
                        "AGGIUNGI FOTO E SCONTORNA (ML KIT)"
                    } else {
                        "SOSTITUISCI FOTO SCONTORNATA"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = ArchitecturalInk
                )
            }
        }

        if (!garment.photoUri.isNullOrBlank()) {
            OutlinedButton(
                onClick = onOpenCutoutEraser,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, PaleGoldHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sheet_eraser_cutout_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoFixHigh,
                    contentDescription = null,
                    tint = TuscanBronze,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "RITOCCA SCONTORNO (GOMMA MANUALE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArchitecturalInk
                )
            }
        }

        OutlinedButton(
            onClick = onToggleLaundry,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(
                1.dp,
                if (garment.inLaundry) AtelierSage else CoutureCrimson.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_toggle_laundry_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalLaundryService,
                contentDescription = null,
                tint = if (garment.inLaundry) AtelierSage else CoutureCrimson,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (garment.inLaundry) "TORNA DISPONIBILE (LAVATO)" else "SEGNA IN LAVANDERIA",
                style = MaterialTheme.typography.labelMedium,
                color = if (garment.inLaundry) AtelierSage else CoutureCrimson
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onWearToday,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ArchitecturalInk, contentColor = OpticalWhite),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sheet_wear_garment_button")
            ) {
                Text("INDOSSA OGGI", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onAddToFitting,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, TuscanBronze),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sheet_add_to_fitting_button")
            ) {
                Text("PROVA", style = MaterialTheme.typography.labelMedium, color = ArchitecturalInk)
            }
        }

        OutlinedButton(
            onClick = onEdit,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_edit_garment_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "MODIFICA DETTAGLI CAPO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleArchive,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, PaleGoldHairline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (garment.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = ArchitecturalInk
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (garment.archived) "RIPRISTINA" else "ARCHIVIA",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArchitecturalInk
                )
            }
            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ELIMINA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DetailMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TuscanBronze
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = ArchitecturalInk
        )
    }
}

@Composable
private fun AtelierQuickToolsRow(
    calendarCount: Int,
    isBatchImporting: Boolean,
    onBatchImport: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPacking: () -> Unit,
    onOpenAnalytics: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("atelier_quick_tools_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AtelierToolTile(
            icon = Icons.Outlined.PhotoLibrary,
            label = if (isBatchImporting) "IN CORSO" else "IMPORTA",
            sublabel = "Fino a 12",
            onClick = onBatchImport,
            enabled = !isBatchImporting,
            tag = "tool_batch_import",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.CalendarMonth,
            label = "DIARIO",
            sublabel = if (calendarCount > 0) "$calendarCount log" else "Pianifica",
            onClick = onOpenCalendar,
            tag = "tool_calendar",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.Luggage,
            label = "VALIGIA",
            sublabel = "Capsule",
            onClick = onOpenPacking,
            tag = "tool_packing",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.Insights,
            label = "ANALISI",
            sublabel = "Rotazione",
            onClick = onOpenAnalytics,
            tag = "tool_analytics",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AtelierToolTile(
    icon: ImageVector,
    label: String,
    sublabel: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BatchImportProgressCard(progress: BatchImportProgress) {
    val fraction = (progress.currentIndex.toFloat() / progress.totalCount.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_import_progress_card"),
        shape = RoundedCornerShape(6.dp),
        color = ChampagneMist,
        border = BorderStroke(1.dp, ChampagneGold)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "IMPORTAZIONE MULTIPLA (${progress.currentIndex}/${progress.totalCount})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TuscanBronze
                )
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArchitecturalInk
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                color = ArchitecturalInk,
                trackColor = OpticalWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = progress.currentLabel,
                style = MaterialTheme.typography.bodySmall,
                color = ArchitecturalInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
