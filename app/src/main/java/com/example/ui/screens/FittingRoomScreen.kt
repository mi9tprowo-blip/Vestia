package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import com.example.model.SavedOutfit
import com.example.model.UiState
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
import com.example.viewmodel.FittingMode
import com.example.viewmodel.FittingRoomState
import kotlinx.coroutines.launch

@Composable
fun FittingRoomScreen(
    garmentsState: UiState<List<Garment>>,
    outfitsState: UiState<List<SavedOutfit>>,
    fittingState: FittingRoomState,
    mannequinModel: MannequinModel,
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
    onUserBodyPhotoChanged: (String?) -> Unit,
    onUpdateGarmentPhoto: (garmentId: String, photoUri: String, bitmap: Bitmap?, statusNote: String) -> Unit,
    onToggleLayer: (Garment) -> Unit,
    onApplyDailyLook: () -> Unit,
    onSaveOutfit: (title: String, occasion: String) -> Unit,
    onDeleteOutfit: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allGarments = (garmentsState as? UiState.Success)?.data ?: emptyList()
    val activeGarments = remember(allGarments) {
        allGarments.filter { !it.archived }
    }
    val savedOutfits = (outfitsState as? UiState.Success)?.data ?: emptyList()

    var activeCategory by remember { mutableStateOf(GarmentCategory.OUTERWEAR) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var pendingPhotoTargetGarment by remember { mutableStateOf<Garment?>(null) }
    var isProcessingCutout by remember { mutableStateOf(false) }

    // Restore persisted user full-body photo once when opening Fitting Room
    LaunchedEffect(Unit) {
        if (fittingState.userBodyPhotoUri == null) {
            val saved = GarmentCutoutEngine.getSavedUserBodyPhotoUri(context)
            if (saved != null) {
                onUserBodyPhotoChanged(saved)
            }
        }
    }

    // Zero-permission Photo Picker for user full-body photo (Play Policy compliant)
    val userBodyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = loadBitmapFromUri(context, uri)
                if (bitmap != null) {
                    val savedUri = GarmentCutoutEngine.saveUserBodyPhoto(context, bitmap)
                    onUserBodyPhotoChanged(savedUri.toString())
                }
            }
        }
    }

    // Zero-permission Photo Picker + ML Kit On-Device Cutout for any garment directly in Fitting Room
    val garmentCutoutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingPhotoTargetGarment
        pendingPhotoTargetGarment = null
        if (uri != null && target != null) {
            scope.launch {
                isProcessingCutout = true
                val bitmap = loadBitmapFromUri(context, uri)
                if (bitmap != null) {
                    val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                    val finalUri = result.cutoutUri.toString()
                    onUpdateGarmentPhoto(target.id, finalUri, bitmap, result.statusNote)
                    val targetCat = GarmentCategory.fromRaw(target.category)
                    if (fittingState.selectedLayers[targetCat]?.id != target.id) {
                        onToggleLayer(target.copy(photoUri = finalUri))
                    }
                    onSelectStageLayer(targetCat)
                }
                isProcessingCutout = false
            }
        }
    }

    val launchCutoutForGarment: (Garment) -> Unit = { garment ->
        pendingPhotoTargetGarment = garment
        garmentCutoutPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mode Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FittingMode.entries.forEach { mode ->
                    val selected = fittingState.mode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onModeChange(mode) },
                        label = {
                            Text(
                                text = mode.labelIt.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArchitecturalInk,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fitting_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // Main Interactive Visual Stage: Mannequin/User Photo OR Interactive Flat-Lay Table
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = WarmAlabaster,
                border = BorderStroke(1.dp, PaleGoldHairline)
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
                            isProcessingCutout = isProcessingCutout,
                            onDragMannequin = onRotateMannequin,
                            onSelectLayer = onSelectStageLayer,
                            onTransformLayer = { cat, dx, dy, scale, rot ->
                                onTransformLayer(cat, false, dx, dy, scale, rot)
                            },
                            onResetStage = { onResetStage(false) },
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
                    HorizontalDivider(color = PaleGoldHairline)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Live CIEDE2000 & Formality Telemetry Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ARMONIA CIEDE2000",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuscanBronze
                            )
                            Text(
                                text = if (fittingState.selectedLayers.isEmpty()) {
                                    "Selezioni capi sotto"
                                } else {
                                    "${fittingState.harmony.score}% — ${fittingState.harmony.harmonyType}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = ArchitecturalInk
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (fittingState.formalityCompatible) {
                                AtelierSage.copy(alpha = 0.12f)
                            } else {
                                CoutureCrimson.copy(alpha = 0.12f)
                            }
                        ) {
                            Text(
                                text = if (fittingState.formalityCompatible) {
                                    "DRESS CODE COERENTE"
                                } else {
                                    "SCARTO FORMALITA"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fittingState.formalityCompatible) AtelierSage else CoutureCrimson,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showSaveDialog = true },
                            enabled = fittingState.selectedLayers.isNotEmpty(),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArchitecturalInk,
                                contentColor = OpticalWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_outfit_button")
                        ) {
                            Icon(Icons.Outlined.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SALVA OUTFIT", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onApplyDailyLook,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, TuscanBronze),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("LOOK DEL GIORNO", style = MaterialTheme.typography.labelMedium, color = ArchitecturalInk)
                        }
                    }
                }
            }
        }

        // Layer Picker Ribbon with Cutout Thumbnails & One-Tap ML Kit Photo Cutout
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "STRATIFICAZIONE CAPI & SCONTORNO FOTO",
                    style = MaterialTheme.typography.labelMedium,
                    color = TuscanBronze
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GarmentCategory.entries.forEach { cat ->
                        val hasLayer = fittingState.selectedLayers.containsKey(cat)
                        FilterChip(
                            selected = activeCategory == cat,
                            onClick = { activeCategory = cat },
                            label = {
                                Text(
                                    text = if (hasLayer) "${cat.labelIt} •" else cat.labelIt,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArchitecturalInk,
                                selectedLabelColor = OpticalWhite,
                                containerColor = OpticalWhite
                            )
                        )
                    }
                }

                val categoryGarments = activeGarments.filter {
                    GarmentCategory.fromRaw(it.category) == activeCategory
                }

                if (categoryGarments.isEmpty()) {
                    Text(
                        text = "Nessun capo attivo in ${activeCategory.labelIt}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        categoryGarments.forEach { garment ->
                            val isSelected = fittingState.selectedLayers[activeCategory]?.id == garment.id
                            val resting = AtelierCareEngine.isResting(garment)
                            val hasPhoto = !garment.photoUri.isNullOrBlank()
                            Surface(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clickable { onToggleLayer(garment) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (isSelected) ChampagneMist else OpticalWhite,
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = if (isSelected) TuscanBronze else PaleGoldHairline
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (hasPhoto) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(WarmAlabaster)
                                                        .border(0.8.dp, ChampagneGold, RoundedCornerShape(4.dp)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AsyncImage(
                                                        model = garment.photoUri,
                                                        contentDescription = garment.name,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(2.dp)
                                                    )
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                                        .border(0.8.dp, PaleGoldHairline, CircleShape)
                                                )
                                            }
                                            Text(
                                                text = if (resting) "IN RIPOSO" else "FORM. ${garment.formality}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (resting) CoutureCrimson else TuscanBronze
                                            )
                                        }

                                        // Quick ML Kit photo cutout trigger on every garment tile
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = WarmAlabaster,
                                            border = BorderStroke(0.8.dp, PaleGoldHairline),
                                            modifier = Modifier
                                                .clickable { launchCutoutForGarment(garment) }
                                                .testTag("cutout_photo_garment_${garment.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCut,
                                                contentDescription = "Scontorna foto reale con ML Kit",
                                                tint = TuscanBronze,
                                                modifier = Modifier
                                                    .padding(5.dp)
                                                    .size(14.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = garment.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = ArchitecturalInk
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cloud Saved Outfits Archive
        item {
            Text(
                text = "ARCHIVIO OUTFIT (${savedOutfits.size})",
                style = MaterialTheme.typography.labelMedium,
                color = TuscanBronze
            )
        }

        if (savedOutfits.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = OpticalWhite,
                    border = BorderStroke(1.dp, PaleGoldHairline)
                ) {
                    Text(
                        text = "Nessun outfit salvato. Componga un abbinamento nel camerino e lo salvi qui.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(savedOutfits, key = { it.id }) { outfit ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = OpticalWhite,
                    border = BorderStroke(1.dp, PaleGoldHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = outfit.occasion.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TuscanBronze
                            )
                            Text(
                                text = outfit.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = ArchitecturalInk
                            )
                            Text(
                                text = "Armonia ${outfit.harmonyScore}% (${outfit.harmonyType}) • ${outfit.garmentIds.size} capi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (outfit.stylistNote.isNotBlank()) {
                                Text(
                                    text = outfit.stylistNote,
                                    style = EditorialItalicStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteOutfit(outfit.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Elimina outfit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var title by remember { mutableStateOf("") }
        var occasion by remember { mutableStateOf("Business Sartoriale") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = OpticalWhite,
            title = { Text("Salva Composizione", style = MaterialTheme.typography.headlineSmall) },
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
                    colors = ButtonDefaults.buttonColors(containerColor = ArchitecturalInk)
                ) {
                    Text("SALVA")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("ANNULLA", color = TuscanBronze)
                }
            }
        )
    }
}
