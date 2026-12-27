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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.ui.components.GarmentThumbnail
import com.example.ui.components.HarmonyMeterBar
import com.example.ui.components.VestiaConfirmDeleteDialog
import com.example.ui.components.contrastColorForHex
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
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.EditorialItalicStyle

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

                // Live Search Bar for 100+ item wardrobes (Indyx-style minimal pill)
                if (allGarments.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "wardrobe_search_bar") {
                        val colorScheme = MaterialTheme.colorScheme
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    "Cerca nel guardaroba...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Cerca nel guardaroba",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Cancella ricerca",
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorScheme.surface,
                                unfocusedContainerColor = colorScheme.surfaceVariant,
                                focusedBorderColor = colorScheme.secondary,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = colorScheme.secondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wardrobe_search_input")
                        )
                    }
                }

                // Category & Care Filter Ribbon
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val colorScheme = MaterialTheme.colorScheme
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
                                shape = RoundedCornerShape(50),
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primary,
                                    selectedLabelColor = colorScheme.onPrimary,
                                    containerColor = colorScheme.surface,
                                    labelColor = colorScheme.onSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = colorScheme.outline,
                                    selectedBorderColor = colorScheme.primary,
                                    borderWidth = 0.75.dp
                                ),
                                modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                // ML Style & Season Tag Filter Ribbon (only visible when a filter is active or browsing)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val colorScheme = MaterialTheme.colorScheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GarmentStyleTag.entries.forEach { tag ->
                            val selected = selectedStyleTag == tag
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedStyleTag = if (selected) null else tag
                                },
                                shape = RoundedCornerShape(50),
                                label = {
                                    Text(
                                        text = tag.labelIt,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.secondary,
                                    selectedLabelColor = colorScheme.onSecondary,
                                    containerColor = Color.Transparent,
                                    labelColor = colorScheme.secondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = colorScheme.secondary.copy(alpha = 0.45f),
                                    selectedBorderColor = colorScheme.secondary,
                                    borderWidth = 0.75.dp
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
                        val colorScheme = MaterialTheme.colorScheme
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Nessun capo in questa sezione",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = "Cambi filtro o cataloghi un nuovo capo nell'atelier.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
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
            containerColor = MaterialTheme.colorScheme.surface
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
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_look_card"),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.primaryContainer,
        border = BorderStroke(0.75.dp, colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "LOOK DEL GIORNO",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.secondary
                    )
                    Text(
                        text = dailyLook?.title ?: "Atelier in Attesa",
                        style = MaterialTheme.typography.displaySmall,
                        color = colorScheme.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                // Compact Alta-style weather capsule
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colorScheme.surface.copy(alpha = 0.86f),
                    border = BorderStroke(0.6.dp, colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(onClick = onRefreshWeather)
                            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WbSunny,
                            contentDescription = "Meteo",
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${weather.city} ${kotlin.math.round(weather.temperatureC).toInt()}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Aggiorna meteo",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Text(
                text = weather.conditionDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (dailyLook != null) {
                // Visual mini-flatlay portrait garment strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    dailyLook.garments.forEach { garment ->
                        val shortCat = when (GarmentCategory.fromRaw(garment.category)) {
                            GarmentCategory.OUTERWEAR -> "Giacca"
                            GarmentCategory.TOP -> "Top"
                            GarmentCategory.BOTTOM -> "Pantaloni"
                            GarmentCategory.SHOES -> "Scarpe"
                            GarmentCategory.ACCESSORIES -> "Extra"
                        }
                        Column(
                            modifier = Modifier.width(70.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GarmentThumbnail(
                                garment = garment,
                                shape = RoundedCornerShape(8.dp),
                                imagePadding = 4.dp,
                                swatchSize = 32.dp,
                                showBorder = false,
                                modifier = Modifier
                                    .size(width = 70.dp, height = 80.dp)
                                    .border(
                                        0.6.dp,
                                        colorScheme.outline.copy(alpha = 0.7f),
                                        RoundedCornerShape(8.dp)
                                    )
                            )
                            Text(
                                text = shortCat,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.1.sp),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Minimalist harmony meter strip
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Armonia ${dailyLook.harmonyScore}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.secondary,
                            maxLines = 1
                        )
                        Text(
                            text = if (restingCount > 0) "$totalActive capi · $restingCount riposo" else "$totalActive capi",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    HarmonyMeterBar(score = dailyLook.harmonyScore, height = 3.dp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onWearDailyLook(dailyLook) },
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wear_daily_look_button")
                    ) {
                        Text(
                            text = "Indossa",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onTryInFitting,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colorScheme.onPrimaryContainer.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_daily_in_fitting_button")
                    ) {
                        Text(
                            text = "Camerino",
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

/**
 * Indyx-inspired museum lookbook card: tall 4:5 borderless studio plate with crisp caption underneath.
 */
@Composable
private fun GarmentAtelierCard(
    garment: Garment,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val swatchColor = remember(garment.colorHex) {
        ColorHarmonyEngine.parseHexColor(garment.colorHex)
    }
    val restHours = remember(garment.lastWornAt, garment.fabric) {
        AtelierCareEngine.restHoursRemaining(garment)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("garment_card_${garment.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tall 4:5 portrait studio plate (borderless tonal surface)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.80f)
                .clip(RoundedCornerShape(8.dp))
                .background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!garment.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = garment.photoUri,
                    contentDescription = garment.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                )
            } else {
                // Architectural minimalist fabric swatch plate
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(1.dp, colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checkroom,
                            contentDescription = null,
                            tint = contrastColorForHex(garment.colorHex).copy(alpha = 0.78f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = garment.colorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            // Laundry or Atelier Care Fiber Rest floating pill (only when active)
            if (garment.inLaundry) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(50),
                    color = CoutureCrimson
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalLaundryService,
                            contentDescription = "In lavanderia",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Lavaggio",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            } else if (restHours > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(50),
                    color = colorScheme.primary.copy(alpha = 0.92f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = "In riposo",
                            tint = ChampagneGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${restHours}h",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        // Clean, readable caption: Name + fabric + wear count
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = garment.name,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(0.5.dp, colorScheme.outline, CircleShape)
                    )
                    Text(
                        text = garment.fabric,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${garment.wearCount}×",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyWardrobeCard(
    onAddGarment: () -> Unit,
    onSeedCapsule: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surface,
        border = BorderStroke(0.75.dp, colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checkroom,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "Il Suo Armadio è Pronto",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Cataloghi il suo primo capo con il riconoscimento fotografico automatico oppure carichi una capsula sartoriale dimostrativa per esplorare Camerino, armonia cromatica e cura delle fibre.",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddGarment,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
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
                border = BorderStroke(0.9.dp, colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("seed_capsule_button")
            ) {
                Text(
                    text = "CARICA CAPSULA DIMOSTRATIVA (6 CAPI)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurface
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
    val colorScheme = MaterialTheme.colorScheme
    val restHours = AtelierCareEngine.restHoursRemaining(garment)
    val requiredRest = AtelierCareEngine.requiredRestHours(garment.fabric)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Large lookbook hero preview plate
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!garment.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = garment.photoUri,
                    contentDescription = garment.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                            .border(1.2.dp, colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checkroom,
                            contentDescription = null,
                            tint = contrastColorForHex(garment.colorHex).copy(alpha = 0.78f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = garment.colorName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.secondary
            )
            Text(
                text = garment.name,
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
            if (garment.brand.isNotBlank()) {
                Text(
                    text = garment.brand,
                    style = EditorialItalicStyle,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.8f), thickness = 0.75.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DetailMetric("FIBRA", garment.fabric)
            DetailMetric("COLORE", garment.colorName)
            DetailMetric("FORMALITÀ", "${garment.formality} / 10")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DetailMetric("STAGIONE", GarmentSeason.fromRaw(garment.season).labelIt)
            DetailMetric("PESO TERMICO", "${garment.thermalWeight} / 5")
            DetailMetric("UTILIZZI", "${garment.wearCount}")
        }

        // ML Style & Season Tags (interactive pill chips)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "TAG STILE E STAGIONE",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.secondary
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
                        shape = RoundedCornerShape(50),
                        label = { Text(tag.labelIt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colorScheme.secondary,
                            selectedLabelColor = colorScheme.onSecondary,
                            containerColor = colorScheme.surfaceVariant,
                            labelColor = colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color.Transparent,
                            selectedBorderColor = colorScheme.secondary
                        )
                    )
                }
            }
        }

        if (requiredRest > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = if (restHours > 0) colorScheme.primaryContainer else AtelierSage.copy(alpha = 0.08f),
                border = BorderStroke(
                    0.8.dp,
                    if (restHours > 0) colorScheme.tertiary else AtelierSage.copy(alpha = 0.35f)
                )
            ) {
                Text(
                    text = if (restHours > 0) {
                        "Atelier Care attivo: fibra nobile in riposo rigenerativo per altre $restHours ore."
                    } else {
                        "Atelier Care: fibra nobile (${requiredRest}h di riposo consigliate dopo l'uso) pronta."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (garment.careGuide.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("CURA SARTORIALE", style = MaterialTheme.typography.labelSmall, color = colorScheme.secondary)
                Text(garment.careGuide, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurface)
            }
        }

        if (garment.editorialNotes.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("NOTE EDITORIALI", style = MaterialTheme.typography.labelSmall, color = colorScheme.secondary)
                Text(garment.editorialNotes, style = EditorialItalicStyle, color = colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Primary CTA Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onWearToday,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                ),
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
                border = BorderStroke(0.9.dp, colorScheme.secondary),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("sheet_add_to_fitting_button")
            ) {
                Text("PROVA", style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurface)
            }
        }

        OutlinedButton(
            onClick = onAttachCutoutPhoto,
            enabled = !isCuttingOutPhoto,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(0.85.dp, colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_cutout_photo_button")
        ) {
            if (isCuttingOutPhoto) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = colorScheme.secondary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("SCONTORNO ML KIT...", style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurface)
            } else {
                Icon(
                    imageVector = Icons.Outlined.ContentCut,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (garment.photoUri.isNullOrBlank()) {
                        "AGGIUNGI FOTO E SCONTORNA"
                    } else {
                        "SOSTITUISCI FOTO SCONTORNATA"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurface
                )
            }
        }

        if (!garment.photoUri.isNullOrBlank()) {
            OutlinedButton(
                onClick = onOpenCutoutEraser,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.85.dp, colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sheet_eraser_cutout_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoFixHigh,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "RITOCCA SCONTORNO (GOMMA MANUALE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurface
                )
            }
        }

        OutlinedButton(
            onClick = onEdit,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(0.85.dp, colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sheet_edit_garment_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colorScheme.secondary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "MODIFICA DETTAGLI CAPO",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurface
            )
        }

        OutlinedButton(
            onClick = onToggleLaundry,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(
                0.85.dp,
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
            OutlinedButton(
                onClick = onToggleArchive,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.85.dp, colorScheme.outline),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = if (garment.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (garment.archived) "RIPRISTINA" else "ARCHIVIA",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurface
                )
            }
            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.85.dp, colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.error
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ELIMINA",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DetailMetric(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colorScheme.onSurface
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
            label = if (isBatchImporting) "Importo..." else "Importa",
            onClick = onBatchImport,
            enabled = !isBatchImporting,
            tag = "tool_batch_import",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.CalendarMonth,
            label = if (calendarCount > 0) "Diario ($calendarCount)" else "Diario",
            onClick = onOpenCalendar,
            tag = "tool_calendar",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.Luggage,
            label = "Valigia",
            onClick = onOpenPacking,
            tag = "tool_packing",
            modifier = Modifier.weight(1f)
        )
        AtelierToolTile(
            icon = Icons.Outlined.Insights,
            label = "Analisi",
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
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(10.dp),
        color = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.1.sp),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BatchImportProgressCard(progress: BatchImportProgress) {
    val colorScheme = MaterialTheme.colorScheme
    val fraction = (progress.currentIndex.toFloat() / progress.totalCount.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_import_progress_card"),
        shape = RoundedCornerShape(10.dp),
        color = colorScheme.primaryContainer,
        border = BorderStroke(0.75.dp, colorScheme.tertiary)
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
                    color = colorScheme.secondary
                )
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onPrimaryContainer
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                color = colorScheme.primary,
                trackColor = colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
            )
            Text(
                text = progress.currentLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
