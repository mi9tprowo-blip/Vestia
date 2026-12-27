package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.GarmentCutoutEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentStyleTag
import com.example.model.MannequinModel
import com.example.model.SavedOutfit
import com.example.model.UiState
import com.example.ui.components.CategoryCarouselDeck
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.HarmonyMeterBar
import com.example.ui.components.OutfitCombinationComposer
import com.example.ui.components.SavedOutfitCombinationCard
import com.example.ui.components.VestiaSegmentedControl
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.CoutureCrimson
import com.example.viewmodel.FittingMode
import com.example.viewmodel.FittingRoomState
import kotlinx.coroutines.launch

private val GeneratorMoodOptions: List<Pair<String?, String>> = listOf(
    null to "Tutti",
    GarmentStyleTag.FORMAL.name to "Formale",
    GarmentStyleTag.CASUAL.name to "Casual",
    GarmentStyleTag.WINTER.name to "Inverno",
    GarmentStyleTag.SUMMER.name to "Estate"
)

@Composable
fun FittingRoomScreen(
    garmentsState: UiState<List<Garment>>,
    outfitsState: UiState<List<SavedOutfit>>,
    fittingState: FittingRoomState,
    mannequinModel: MannequinModel,
    isSavingOutfit: Boolean,
    isPreviewMode: Boolean,
    onModeChange: (FittingMode) -> Unit,
    onRotateMannequin: (Float) -> Unit,
    onSelectStageLayer: (GarmentCategory?) -> Unit,
    onTransformLayer: (
        category: GarmentCategory,
        isFlatLay: Boolean,
        deltaX: Float,
        deltaY: Float,
        scaleFactor: Float,
        rotationDelta: Float
    ) -> Unit,
    onResetStage: (isFlatLay: Boolean) -> Unit,
    onToggleOpenCoatFront: () -> Unit,
    onUserBodyPhotoChanged: (String?) -> Unit,
    onUpdateGarmentPhoto: (garmentId: String, photoUri: String, bitmap: Bitmap?, statusNote: String) -> Unit,
    onQuickAddPhotoToCarousel: (category: GarmentCategory, photoUri: String, bitmap: Bitmap?, statusNote: String) -> Unit,
    onSelectCategoryGarment: (GarmentCategory, Garment?) -> Unit,
    onToggleLayer: (Garment) -> Unit,
    onGenerateOutfit: () -> Unit,
    onSelectGeneratorMood: (String?) -> Unit,
    onSaveOutfit: (title: String, occasion: String) -> Unit,
    onSaveCombination: (
        title: String,
        occasion: String,
        selectedGarments: List<Garment>,
        onSaved: () -> Unit
    ) -> Unit,
    onTrySavedOutfit: (SavedOutfit) -> Unit,
    onWearSavedOutfit: (SavedOutfit) -> Unit,
    onDeleteOutfit: (String) -> Unit,
    onShareCurrentOutfit: () -> Unit,
    onShareSavedOutfit: (SavedOutfit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allGarments = (garmentsState as? UiState.Success)?.data ?: emptyList()
    val garmentsById = remember(allGarments) { allGarments.associateBy { it.id } }
    val savedOutfits = (outfitsState as? UiState.Success)?.data ?: emptyList()
    val currentFittingLayers by androidx.compose.runtime.rememberUpdatedState(fittingState.selectedLayers)

    var showSaveDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pendingPhotoTargetGarmentId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var pendingNewCategoryForPhotoName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraCaptureUriString by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var isProcessingCutout by remember { mutableStateOf(false) }
    var photoErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (fittingState.userBodyPhotoUri == null) {
            val saved = GarmentCutoutEngine.getSavedUserBodyPhotoUriAsync(context)
            if (saved != null) {
                onUserBodyPhotoChanged(saved)
            }
        }
    }

    val userBodyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                photoErrorMessage = null
                val bitmap = com.example.ui.util.loadBitmapFromUriAsync(context, uri, maxSide = 1280)
                if (bitmap != null) {
                    val savedUri = GarmentCutoutEngine.saveUserBodyPhoto(context, bitmap)
                    onUserBodyPhotoChanged(savedUri.toString())
                    if (!bitmap.isRecycled) bitmap.recycle()
                } else {
                    photoErrorMessage = "Impossibile caricare la foto selezionata."
                }
            }
        }
    }

    val garmentCutoutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = pendingPhotoTargetGarmentId
        pendingPhotoTargetGarmentId = null
        val target = targetId?.let { garmentsById[it] }
        if (uri != null && target != null) {
            scope.launch {
                isProcessingCutout = true
                photoErrorMessage = null
                val bitmap = com.example.ui.util.loadBitmapFromUriAsync(context, uri)
                if (bitmap != null) {
                    val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                    val finalUri = result.cutoutUri.toString()
                    onUpdateGarmentPhoto(target.id, finalUri, bitmap, result.statusNote)
                    val targetCat = GarmentCategory.fromRaw(target.category)
                    if (currentFittingLayers[targetCat]?.id != target.id) {
                        onToggleLayer(target.copy(photoUri = finalUri))
                    }
                    onSelectStageLayer(targetCat)
                } else {
                    photoErrorMessage = "Impossibile leggere la foto del capo."
                }
                isProcessingCutout = false
            }
        }
    }

    val carouselGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetCategory = pendingNewCategoryForPhotoName?.let { GarmentCategory.fromRaw(it) }
        pendingNewCategoryForPhotoName = null
        if (uri != null && targetCategory != null) {
            scope.launch {
                isProcessingCutout = true
                photoErrorMessage = null
                val bitmap = com.example.ui.util.loadBitmapFromUriAsync(context, uri)
                if (bitmap != null) {
                    val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                    onQuickAddPhotoToCarousel(
                        targetCategory,
                        result.cutoutUri.toString(),
                        bitmap,
                        result.statusNote
                    )
                } else {
                    photoErrorMessage = "Impossibile leggere la foto selezionata."
                }
                isProcessingCutout = false
            }
        }
    }

    val carouselCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val targetCategory = pendingNewCategoryForPhotoName?.let { GarmentCategory.fromRaw(it) }
        val captureUri = pendingCameraCaptureUriString?.let { Uri.parse(it) }
        pendingNewCategoryForPhotoName = null
        pendingCameraCaptureUriString = null
        if (success && captureUri != null && targetCategory != null) {
            scope.launch {
                isProcessingCutout = true
                photoErrorMessage = null
                val bitmap = com.example.ui.util.loadBitmapFromUriAsync(context, captureUri)
                if (bitmap != null) {
                    val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                    onQuickAddPhotoToCarousel(
                        targetCategory,
                        result.cutoutUri.toString(),
                        bitmap,
                        result.statusNote
                    )
                } else {
                    photoErrorMessage = "Impossibile leggere lo scatto fotografico."
                }
                isProcessingCutout = false
            }
        }
    }

    val launchCutoutForGarment: (Garment) -> Unit = { garment ->
        pendingPhotoTargetGarmentId = garment.id
        garmentCutoutPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchCameraForCategory: (GarmentCategory) -> Unit = { category ->
        try {
            val uri = GarmentCutoutEngine.createCameraCaptureUri(context)
            pendingNewCategoryForPhotoName = category.name
            pendingCameraCaptureUriString = uri.toString()
            carouselCameraLauncher.launch(uri)
        } catch (_: Exception) {
            photoErrorMessage = "Impossibile avviare la fotocamera su questo dispositivo."
        }
    }

    val launchGalleryForCategory: (GarmentCategory) -> Unit = { category ->
        pendingNewCategoryForPhotoName = category.name
        carouselGalleryPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (photoErrorMessage != null) {
            item(key = "fitting_photo_error") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = photoErrorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        // Sleek Segmented Pill Mode Switcher
        item {
            VestiaSegmentedControl(
                options = FittingMode.entries,
                selectedOption = fittingState.mode,
                labelProvider = { it.labelIt },
                onSelect = onModeChange,
                testTagPrefix = "fitting_mode"
            )
        }

        // Main Visual Stage OR Dedicated Outfit Combination Composer
        if (fittingState.mode == FittingMode.COMBINATIONS) {
            item {
                OutfitCombinationComposer(
                    garments = allGarments,
                    isSaving = isSavingOutfit,
                    isPreviewMode = isPreviewMode,
                    onSaveCombination = onSaveCombination
                )
            }
        } else {
            item {
                val colorScheme = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(0.75.dp, colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (fittingState.mode == FittingMode.MANNEQUIN) {
                            InteractiveMannequinStage(
                                mannequinModel = mannequinModel,
                                layers = fittingState.selectedLayers,
                                transforms = fittingState.mannequinTransforms,
                                activeCategory = fittingState.activeStageCategory,
                                userBodyPhotoUri = fittingState.userBodyPhotoUri,
                                rotationDegrees = fittingState.rotationDegrees,
                                openCoatFront = fittingState.openCoatFront,
                                isProcessingCutout = isProcessingCutout,
                                onDragMannequin = onRotateMannequin,
                                onSelectLayer = onSelectStageLayer,
                                onTransformLayer = { cat, dx, dy, scale, rot ->
                                    onTransformLayer(cat, false, dx, dy, scale, rot)
                                },
                                onResetStage = { onResetStage(false) },
                                onToggleOpenCoatFront = onToggleOpenCoatFront,
                                onPickUserBodyPhoto = {
                                    userBodyPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearUserBodyPhoto = {
                                    GarmentCutoutEngine.clearUserBodyPhoto(context)
                                    onUserBodyPhotoChanged(null)
                                },
                                onAttachCutoutForGarment = launchCutoutForGarment
                            )
                        } else {
                            InteractiveFlatLayStage(
                                layers = fittingState.selectedLayers,
                                transforms = fittingState.flatLayTransforms,
                                activeCategory = fittingState.activeStageCategory,
                                isProcessingCutout = isProcessingCutout,
                                onSelectLayer = onSelectStageLayer,
                                onTransformLayer = { cat, dx, dy, scale, rot ->
                                    onTransformLayer(cat, true, dx, dy, scale, rot)
                                },
                                onResetStage = { onResetStage(true) },
                                onAttachCutoutForGarment = launchCutoutForGarment
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = colorScheme.outline.copy(alpha = 0.7f), thickness = 0.6.dp)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Live Harmony & Dress Code Telemetry Bar
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ARMONIA CROMATICA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.secondary
                                    )
                                    Text(
                                        text = if (fittingState.selectedLayers.isEmpty()) {
                                            "Scorra i caroselli qui sotto"
                                        } else {
                                            "${fittingState.harmony.score}% — ${fittingState.harmony.harmonyType}"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (fittingState.formalityCompatible) {
                                            AtelierSage.copy(alpha = 0.12f)
                                        } else {
                                            CoutureCrimson.copy(alpha = 0.12f)
                                        }
                                    ) {
                                        Text(
                                            text = if (fittingState.formalityCompatible) {
                                                "COERENTE"
                                            } else {
                                                "SCARTO"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (fittingState.formalityCompatible) AtelierSage else CoutureCrimson,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = onShareCurrentOutfit,
                                        enabled = fittingState.selectedLayers.isNotEmpty(),
                                        modifier = Modifier.testTag("share_current_outfit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = "Condividi look card editoriale",
                                            tint = if (fittingState.selectedLayers.isNotEmpty()) {
                                                colorScheme.secondary
                                            } else {
                                                colorScheme.outline
                                            }
                                        )
                                    }
                                }
                            }
                            if (fittingState.selectedLayers.isNotEmpty()) {
                                HarmonyMeterBar(score = fittingState.harmony.score, height = 2.5.dp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Style Mood Pill Chips for Smart Outfit Generator
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeneratorMoodOptions.forEach { (tagValue, label) ->
                                val isSelected = fittingState.generatorMoodTag == tagValue
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectGeneratorMood(tagValue) },
                                    shape = RoundedCornerShape(50),
                                    label = { Text(label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colorScheme.secondary,
                                        selectedLabelColor = colorScheme.onSecondary,
                                        containerColor = colorScheme.surfaceVariant,
                                        labelColor = colorScheme.onSurfaceVariant
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = androidx.compose.ui.graphics.Color.Transparent,
                                        selectedBorderColor = colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("generator_mood_${tagValue?.lowercase() ?: "all"}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Primary Actions: Smart Generate Outfit + Save Outfit
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onGenerateOutfit,
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("generate_outfit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("GENERA", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { showSaveDialog = true },
                                enabled = fittingState.selectedLayers.isNotEmpty(),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(0.9.dp, colorScheme.secondary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_outfit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdded,
                                    contentDescription = null,
                                    tint = colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SALVA LOOK", style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            // Interactive Horizontal Swipeable Carousels Divided by Category
            item {
                CategoryCarouselDeck(
                    garments = allGarments,
                    selectedLayers = fittingState.selectedLayers,
                    onSelectCategoryGarment = onSelectCategoryGarment,
                    onTakePhotoForCategory = launchCameraForCategory,
                    onPickGalleryPhotoForCategory = launchGalleryForCategory,
                    onAttachCutoutForGarment = launchCutoutForGarment
                )
            }
        }

        // Saved Outfits Archive
        item {
            EditorialSectionHeader(
                eyebrow = "Archivio Lookbook",
                title = "Combinazioni salvate (${savedOutfits.size})"
            )
        }

        if (savedOutfits.isEmpty()) {
            item {
                val colorScheme = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Nessuna combinazione salvata. Scorra i caroselli per vestire il manichino o tocchi \"Genera\" e salvi il look.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(savedOutfits, key = { it.id }) { outfit ->
                SavedOutfitCombinationCard(
                    outfit = outfit,
                    garmentsById = garmentsById,
                    onTryInFitting = { onTrySavedOutfit(outfit) },
                    onWearOutfit = { onWearSavedOutfit(outfit) },
                    onDelete = { onDeleteOutfit(outfit.id) },
                    onShareOutfit = { onShareSavedOutfit(outfit) }
                )
            }
        }
    }

    if (showSaveDialog) {
        val colorScheme = MaterialTheme.colorScheme
        var title by remember { mutableStateOf("") }
        var occasion by remember { mutableStateOf("Quotidiano Sartoriale") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = colorScheme.surface,
            title = { Text("Salva Composizione", style = MaterialTheme.typography.headlineSmall, color = colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        label = { Text("Titolo editoriale") },
                        placeholder = { Text("es. Mattina in Brera") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = occasion,
                        onValueChange = { occasion = it.take(60) },
                        label = { Text("Occasione") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveOutfit(title, occasion)
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    )
                ) {
                    Text("SALVA")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("ANNULLA", color = colorScheme.secondary)
                }
            }
        )
    }
}
