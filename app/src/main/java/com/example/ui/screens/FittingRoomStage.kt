package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
import com.example.viewmodel.LayerTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

private val SartorialZOrder = listOf(
    GarmentCategory.BOTTOM,
    GarmentCategory.SHOES,
    GarmentCategory.TOP,
    GarmentCategory.OUTERWEAR,
    GarmentCategory.ACCESSORIES
)

private data class StageSlotSpec(
    val centerXFraction: Float,
    val centerYFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val defaultRotation: Float = 0f
)

private fun mannequinSlotFor(category: GarmentCategory): StageSlotSpec = when (category) {
    GarmentCategory.TOP -> StageSlotSpec(0.50f, 0.36f, 0.44f, 0.34f)
    GarmentCategory.OUTERWEAR -> StageSlotSpec(0.50f, 0.42f, 0.54f, 0.44f)
    GarmentCategory.BOTTOM -> StageSlotSpec(0.50f, 0.67f, 0.42f, 0.36f)
    GarmentCategory.SHOES -> StageSlotSpec(0.50f, 0.89f, 0.34f, 0.16f)
    GarmentCategory.ACCESSORIES -> StageSlotSpec(0.79f, 0.30f, 0.25f, 0.22f)
}

private fun flatLaySlotFor(category: GarmentCategory): StageSlotSpec = when (category) {
    GarmentCategory.OUTERWEAR -> StageSlotSpec(0.28f, 0.38f, 0.46f, 0.48f, defaultRotation = -3f)
    GarmentCategory.TOP -> StageSlotSpec(0.70f, 0.29f, 0.40f, 0.36f, defaultRotation = 2.5f)
    GarmentCategory.BOTTOM -> StageSlotSpec(0.58f, 0.70f, 0.42f, 0.44f, defaultRotation = -1.5f)
    GarmentCategory.SHOES -> StageSlotSpec(0.23f, 0.80f, 0.32f, 0.24f, defaultRotation = 4f)
    GarmentCategory.ACCESSORIES -> StageSlotSpec(0.83f, 0.60f, 0.25f, 0.24f, defaultRotation = -4f)
}

@Composable
fun InteractiveMannequinStage(
    mannequinModel: MannequinModel,
    layers: Map<GarmentCategory, Garment>,
    transforms: Map<GarmentCategory, LayerTransform>,
    activeCategory: GarmentCategory?,
    userBodyPhotoUri: String?,
    rotationDegrees: Float,
    isProcessingCutout: Boolean,
    onDragMannequin: (Float) -> Unit,
    onSelectLayer: (GarmentCategory?) -> Unit,
    onTransformLayer: (GarmentCategory, Float, Float, Float, Float) -> Unit,
    onResetStage: () -> Unit,
    onPickUserBodyPhoto: () -> Unit,
    onClearUserBodyPhoto: () -> Unit,
    onAttachCutoutForGarment: (Garment) -> Unit
) {
    val photoLayersCount = layers.values.count { !it.photoUri.isNullOrBlank() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Stage header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (userBodyPhotoUri != null) {
                        "PROVA SU TUA FOTO"
                    } else {
                        "MANICHINO ${mannequinModel.labelIt.uppercase()}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = if (photoLayersCount > 0) {
                        "Trascina o pizzica i capi scontornati"
                    } else {
                        "${rotationDegrees.toInt()}° — Trascina per ruotare"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (userBodyPhotoUri != null) ArchitecturalInk else OpticalWhite,
                    border = BorderStroke(1.dp, if (userBodyPhotoUri != null) ArchitecturalInk else PaleGoldHairline),
                    modifier = Modifier
                        .clickable { onPickUserBodyPhoto() }
                        .testTag("pick_user_body_photo_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = "Carica tua foto",
                            tint = if (userBodyPhotoUri != null) ChampagneGold else ArchitecturalInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (userBodyPhotoUri != null) "CAMBIA FOTO" else "MIA FOTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (userBodyPhotoUri != null) OpticalWhite else ArchitecturalInk
                        )
                    }
                }

                if (userBodyPhotoUri != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = OpticalWhite,
                        border = BorderStroke(1.dp, PaleGoldHairline),
                        modifier = Modifier
                            .clickable { onClearUserBodyPhoto() }
                            .testTag("clear_user_body_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Torna al manichino",
                            tint = ArchitecturalInk,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(14.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = OpticalWhite,
                    border = BorderStroke(1.dp, PaleGoldHairline),
                    modifier = Modifier
                        .clickable { onResetStage() }
                        .testTag("reset_mannequin_stage_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Ripristina posizioni",
                        tint = TuscanBronze,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(14.dp)
                    )
                }
            }
        }

        // Interactive Canvas Stage
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp),
            shape = RoundedCornerShape(6.dp),
            color = OpticalWhite,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFAF8F3), Color(0xFFF1ECE1))
                        )
                    )
                    .pointerInput(userBodyPhotoUri) {
                        detectTapGestures(onTap = { onSelectLayer(null) })
                    }
                    .pointerInput(userBodyPhotoUri) {
                        if (userBodyPhotoUri == null) {
                            detectHorizontalDragGestures { _, dragAmount ->
                                onDragMannequin(dragAmount * 0.55f)
                            }
                        }
                    }
            ) {
                val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val stageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

                // Base Layer: User Body Photo OR Sculpted Atelier Mannequin
                if (userBodyPhotoUri != null) {
                    AsyncImage(
                        model = userBodyPhotoUri,
                        contentDescription = "Silhouette personale",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                } else {
                    AtelierMannequinBackdropCanvas(
                        mannequinModel = mannequinModel,
                        layersWithoutPhotos = layers.filterValues { it.photoUri.isNullOrBlank() },
                        rotationDegrees = rotationDegrees
                    )
                }

                // Real Photo Cutout Layers in Sartorial Z-Order
                SartorialZOrder.forEach { category ->
                    val garment = layers[category] ?: return@forEach
                    val photoUri = garment.photoUri?.takeIf { it.isNotBlank() } ?: return@forEach
                    val slot = mannequinSlotFor(category)
                    val transform = transforms[category] ?: LayerTransform()
                    val isSelected = activeCategory == category

                    val boxW = maxWidth * slot.widthFraction
                    val boxH = maxHeight * slot.heightFraction
                    val baseX = stageWidthPx * slot.centerXFraction - with(LocalDensity.current) { boxW.toPx() } / 2f
                    val baseY = stageHeightPx * slot.centerYFraction - with(LocalDensity.current) { boxH.toPx() } / 2f

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (baseX + transform.offsetX).roundToInt(),
                                    (baseY + transform.offsetY).roundToInt()
                                )
                            }
                            .size(width = boxW, height = boxH)
                            .graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                rotationZ = slot.defaultRotation + transform.rotation
                            }
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = 1.4.dp,
                                        color = ChampagneGold,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .pointerInput(category, garment.id) {
                                detectTapGestures(onTap = { onSelectLayer(category) })
                            }
                            .pointerInput(category, garment.id) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    onTransformLayer(category, pan.x, pan.y, zoom, rotation)
                                }
                            }
                            .testTag("stage_layer_${category.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = garment.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isProcessingCutout) {
                    CutoutLoadingOverlay()
                }
            }
        }

        // Precision controls for active layer (or subtle hint)
        val activeGarment = activeCategory?.let { layers[it] }
        if (activeCategory != null && activeGarment != null) {
            ActiveLayerControlBar(
                category = activeCategory,
                garment = activeGarment,
                onScaleDown = { onTransformLayer(activeCategory, 0f, 0f, 0.88f, 0f) },
                onScaleUp = { onTransformLayer(activeCategory, 0f, 0f, 1.12f, 0f) },
                onRotateLeft = { onTransformLayer(activeCategory, 0f, 0f, 1f, -6f) },
                onRotateRight = { onTransformLayer(activeCategory, 0f, 0f, 1f, 6f) },
                onAttachPhoto = { onAttachCutoutForGarment(activeGarment) }
            )
        }
    }
}

@Composable
fun InteractiveFlatLayStage(
    layers: Map<GarmentCategory, Garment>,
    transforms: Map<GarmentCategory, LayerTransform>,
    activeCategory: GarmentCategory?,
    isProcessingCutout: Boolean,
    onSelectLayer: (GarmentCategory?) -> Unit,
    onTransformLayer: (GarmentCategory, Float, Float, Float, Float) -> Unit,
    onResetStage: () -> Unit,
    onAttachCutoutForGarment: (Garment) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TAVOLO SARTORIALE — FLAT-LAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Sposta, ruota e ridimensiona i capi reali",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = OpticalWhite,
                border = BorderStroke(1.dp, PaleGoldHairline),
                modifier = Modifier
                    .clickable { onResetStage() }
                    .testTag("reset_flatlay_stage_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Riordina flat-lay",
                        tint = TuscanBronze,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "RIORDINA",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArchitecturalInk
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp),
            shape = RoundedCornerShape(6.dp),
            color = OpticalWhite,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFCFBF8), Color(0xFFF0EAE0))
                        )
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onSelectLayer(null) })
                    }
            ) {
                // Architectural studio framing lines
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val margin = 14.dp.toPx()
                    drawRect(
                        color = PaleGoldHairline.copy(alpha = 0.7f),
                        topLeft = Offset(margin, margin),
                        size = Size(size.width - margin * 2f, size.height - margin * 2f),
                        style = Stroke(width = 1f)
                    )
                }

                if (layers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Selezioni i capi dal nastro inferiore per comporre il moodboard flat-lay.",
                            style = EditorialItalicStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    val stageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

                    SartorialZOrder.forEach { category ->
                        val garment = layers[category] ?: return@forEach
                        val slot = flatLaySlotFor(category)
                        val transform = transforms[category] ?: LayerTransform()
                        val isSelected = activeCategory == category

                        val boxW = maxWidth * slot.widthFraction
                        val boxH = maxHeight * slot.heightFraction
                        val baseX = stageWidthPx * slot.centerXFraction - with(LocalDensity.current) { boxW.toPx() } / 2f
                        val baseY = stageHeightPx * slot.centerYFraction - with(LocalDensity.current) { boxH.toPx() } / 2f

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (baseX + transform.offsetX).roundToInt(),
                                        (baseY + transform.offsetY).roundToInt()
                                    )
                                }
                                .size(width = boxW, height = boxH)
                                .graphicsLayer {
                                    scaleX = transform.scale
                                    scaleY = transform.scale
                                    rotationZ = slot.defaultRotation + transform.rotation
                                }
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = ChampagneGold,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .pointerInput(category, garment.id) {
                                    detectTapGestures(onTap = { onSelectLayer(category) })
                                }
                                .pointerInput(category, garment.id) {
                                    detectTransformGestures { _, pan, zoom, rotation ->
                                        onTransformLayer(category, pan.x, pan.y, zoom, rotation)
                                    }
                                }
                                .testTag("flatlay_layer_${category.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!garment.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = garment.photoUri,
                                    contentDescription = garment.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                )
                            } else {
                                FlatLaySwatchCard(garment = garment)
                            }
                        }
                    }
                }

                if (isProcessingCutout) {
                    CutoutLoadingOverlay()
                }
            }
        }

        val activeGarment = activeCategory?.let { layers[it] }
        if (activeCategory != null && activeGarment != null) {
            ActiveLayerControlBar(
                category = activeCategory,
                garment = activeGarment,
                onScaleDown = { onTransformLayer(activeCategory, 0f, 0f, 0.88f, 0f) },
                onScaleUp = { onTransformLayer(activeCategory, 0f, 0f, 1.12f, 0f) },
                onRotateLeft = { onTransformLayer(activeCategory, 0f, 0f, 1f, -6f) },
                onRotateRight = { onTransformLayer(activeCategory, 0f, 0f, 1f, 6f) },
                onAttachPhoto = { onAttachCutoutForGarment(activeGarment) }
            )
        }
    }
}

@Composable
private fun FlatLaySwatchCard(garment: Garment) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
        shape = RoundedCornerShape(6.dp),
        color = OpticalWhite.copy(alpha = 0.96f),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                    .border(1.2.dp, ChampagneGold, CircleShape)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze,
                maxLines = 1
            )
            Text(
                text = garment.name,
                style = MaterialTheme.typography.bodySmall,
                color = ArchitecturalInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ActiveLayerControlBar(
    category: GarmentCategory,
    garment: Garment,
    onScaleDown: () -> Unit,
    onScaleUp: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onAttachPhoto: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = ChampagneMist,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${category.labelIt.uppercase()} — ${garment.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArchitecturalInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ArchitecturalInk,
                    modifier = Modifier
                        .clickable(onClick = onAttachPhoto)
                        .testTag("stage_attach_cutout_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCut,
                            contentDescription = "Scontorna foto",
                            tint = ChampagneGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (garment.photoUri.isNullOrBlank()) "AGGIUNGI FOTO" else "CAMBIA FOTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = OpticalWhite
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onScaleDown, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Riduci scala", tint = ArchitecturalInk)
                }
                IconButton(onClick = onScaleUp, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Aumenta scala", tint = ArchitecturalInk)
                }
                IconButton(onClick = onRotateLeft, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.RotateLeft, contentDescription = "Ruota sinistra", tint = ArchitecturalInk)
                }
                IconButton(onClick = onRotateRight, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Ruota destra", tint = ArchitecturalInk)
                }
            }
        }
    }
}

@Composable
private fun CutoutLoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OpticalWhite.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(color = TuscanBronze, strokeWidth = 2.2.dp)
            Text(
                text = "SCONTORNO ML KIT ON-DEVICE...",
                style = MaterialTheme.typography.labelSmall,
                color = ArchitecturalInk
            )
        }
    }
}

@Composable
private fun AtelierMannequinBackdropCanvas(
    mannequinModel: MannequinModel,
    layersWithoutPhotos: Map<GarmentCategory, Garment>,
    rotationDegrees: Float
) {
    val topColor = layersWithoutPhotos[GarmentCategory.TOP]?.let { ColorHarmonyEngine.parseHexColor(it.colorHex) }
    val outerColor = layersWithoutPhotos[GarmentCategory.OUTERWEAR]?.let { ColorHarmonyEngine.parseHexColor(it.colorHex) }
    val bottomColor = layersWithoutPhotos[GarmentCategory.BOTTOM]?.let { ColorHarmonyEngine.parseHexColor(it.colorHex) }
    val shoesColor = layersWithoutPhotos[GarmentCategory.SHOES]?.let { ColorHarmonyEngine.parseHexColor(it.colorHex) }
    val accColor = layersWithoutPhotos[GarmentCategory.ACCESSORIES]?.let { ColorHarmonyEngine.parseHexColor(it.colorHex) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val h = size.height
        val rad = Math.toRadians(rotationDegrees.toDouble())
        val widthFactor = (0.72f + 0.28f * abs(cos(rad)).toFloat())
        val isHomme = mannequinModel == MannequinModel.HOMME

        // Pedestal shadow & couture brass stand
        drawOval(
            color = PaleGoldHairline,
            topLeft = Offset(cx - 64f, h - 22f),
            size = Size(128f, 14f)
        )
        drawLine(
            color = ChampagneGold,
            start = Offset(cx, h * 0.13f),
            end = Offset(cx, h - 16f),
            strokeWidth = 3f
        )

        // Sculpted atelier neck finial
        drawCircle(
            color = TuscanBronze,
            radius = 10f,
            center = Offset(cx, h * 0.11f)
        )

        val shoulderHalf = (if (isHomme) 64f else 52f) * widthFactor
        val waistHalf = (if (isHomme) 48f else 36f) * widthFactor
        val hipHalf = (if (isHomme) 52f else 56f) * widthFactor

        // Sculpted linen dress-form torso
        val torsoPath = Path().apply {
            moveTo(cx - 14f, h * 0.15f)
            lineTo(cx + 14f, h * 0.15f)
            lineTo(cx + shoulderHalf, h * 0.22f)
            lineTo(cx + waistHalf, h * 0.47f)
            lineTo(cx + hipHalf, h * 0.56f)
            lineTo(cx - hipHalf, h * 0.56f)
            lineTo(cx - waistHalf, h * 0.47f)
            lineTo(cx - shoulderHalf, h * 0.22f)
            close()
        }
        drawPath(
            path = torsoPath,
            brush = Brush.verticalGradient(listOf(Color(0xFFEDE6DA), Color(0xFFDCD2C2)))
        )
        drawPath(path = torsoPath, color = ChampagneGold, style = Stroke(width = 1.5f))

        // Vertical tailoring seam line
        drawLine(
            color = ChampagneGold.copy(alpha = 0.55f),
            start = Offset(cx, h * 0.15f),
            end = Offset(cx, h * 0.56f),
            strokeWidth = 1f
        )

        // Vector drapery fallback for garments without a photo yet
        if (topColor != null) {
            drawPath(path = torsoPath, color = topColor.copy(alpha = 0.92f))
            drawPath(path = torsoPath, color = ChampagneGold.copy(alpha = 0.6f), style = Stroke(width = 1.2f))
        }

        if (outerColor != null) {
            val leftLapel = Path().apply {
                moveTo(cx - 16f, h * 0.16f)
                lineTo(cx - shoulderHalf - 8f, h * 0.22f)
                lineTo(cx - hipHalf - 5f, h * 0.62f)
                lineTo(cx - 10f, h * 0.62f)
                lineTo(cx - 12f, h * 0.34f)
                close()
            }
            val rightLapel = Path().apply {
                moveTo(cx + 16f, h * 0.16f)
                lineTo(cx + shoulderHalf + 8f, h * 0.22f)
                lineTo(cx + hipHalf + 5f, h * 0.62f)
                lineTo(cx + 10f, h * 0.62f)
                lineTo(cx + 12f, h * 0.34f)
                close()
            }
            drawPath(leftLapel, color = outerColor)
            drawPath(rightLapel, color = outerColor)
            drawPath(leftLapel, color = ChampagneGold, style = Stroke(width = 1f))
            drawPath(rightLapel, color = ChampagneGold, style = Stroke(width = 1f))
        }

        if (bottomColor != null) {
            val legWidth = (hipHalf * 0.85f).coerceAtLeast(22f)
            drawRoundRect(
                color = bottomColor,
                topLeft = Offset(cx - hipHalf + 4f, h * 0.56f),
                size = Size(legWidth, h * 0.30f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = bottomColor,
                topLeft = Offset(cx + 2f, h * 0.56f),
                size = Size(legWidth, h * 0.30f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }

        if (shoesColor != null) {
            drawRoundRect(
                color = shoesColor,
                topLeft = Offset(cx - 40f * widthFactor, h * 0.87f),
                size = Size(30f * widthFactor, 14f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = shoesColor,
                topLeft = Offset(cx + 10f * widthFactor, h * 0.87f),
                size = Size(30f * widthFactor, 14f),
                cornerRadius = CornerRadius(5f, 5f)
            )
        }

        if (accColor != null) {
            drawRoundRect(
                color = accColor,
                topLeft = Offset(cx - waistHalf, h * 0.46f),
                size = Size(waistHalf * 2f, 9f),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}
