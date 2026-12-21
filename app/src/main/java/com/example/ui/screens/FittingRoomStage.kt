package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Layers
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
import com.example.ui.mannequin3d.Mannequin3DViewport
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
import com.example.viewmodel.LayerTransform
import kotlin.math.roundToInt

/**
 * Deterministic anatomical Z-order from base to outermost layer:
 * Shoes -> Bottom -> Top (shirt/t-shirt) -> Outerwear (coat/blazer OVER top) -> Accessories.
 */
private val SartorialZOrder = listOf(
    GarmentCategory.SHOES,
    GarmentCategory.BOTTOM,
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

private fun bodyPhotoSlotFor(category: GarmentCategory): StageSlotSpec = when (category) {
    GarmentCategory.TOP -> StageSlotSpec(0.50f, 0.365f, 0.44f, 0.30f)
    GarmentCategory.OUTERWEAR -> StageSlotSpec(0.50f, 0.430f, 0.56f, 0.45f)
    GarmentCategory.BOTTOM -> StageSlotSpec(0.50f, 0.680f, 0.40f, 0.38f)
    GarmentCategory.SHOES -> StageSlotSpec(0.50f, 0.908f, 0.30f, 0.12f)
    GarmentCategory.ACCESSORIES -> StageSlotSpec(0.80f, 0.42f, 0.22f, 0.20f)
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
    openCoatFront: Boolean,
    isProcessingCutout: Boolean,
    onDragMannequin: (Float) -> Unit,
    onSelectLayer: (GarmentCategory?) -> Unit,
    onTransformLayer: (GarmentCategory, Float, Float, Float, Float) -> Unit,
    onResetStage: () -> Unit,
    onToggleOpenCoatFront: () -> Unit,
    onPickUserBodyPhoto: () -> Unit,
    onClearUserBodyPhoto: () -> Unit,
    onAttachCutoutForGarment: (Garment) -> Unit
) {
    val hasOuterwear = layers.containsKey(GarmentCategory.OUTERWEAR)
    val hasCoatOverTop = layers.containsKey(GarmentCategory.TOP) && hasOuterwear
    var reset3DSignal by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Stage header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (userBodyPhotoUri != null) {
                        "PROVA SU TUA FOTO"
                    } else {
                        "MANICHINO 3D ${mannequinModel.labelIt.uppercase()}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = when {
                        userBodyPhotoUri != null -> "Trascina o pizzica i capi scontornati sulla foto"
                        hasCoatOverTop -> "Cappotto 3D sopra il Top • Trascina per ruotare 360°"
                        else -> "Trascina per ruotare 360° • Pizzica per zoom"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasOuterwear) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (openCoatFront) ChampagneMist else OpticalWhite,
                        border = BorderStroke(1.dp, if (openCoatFront) ChampagneGold else PaleGoldHairline),
                        modifier = Modifier
                            .clickable { onToggleOpenCoatFront() }
                            .testTag("toggle_open_coat_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Layers,
                                contentDescription = "Apri o chiudi cappotto 3D",
                                tint = TuscanBronze,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (openCoatFront) "APERTO" else "CHIUSO",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArchitecturalInk
                            )
                        }
                    }
                }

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
                            text = if (userBodyPhotoUri != null) "FOTO" else "MIA FOTO",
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
                            contentDescription = "Torna al manichino 3D",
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
                        .clickable {
                            reset3DSignal++
                            onResetStage()
                        }
                        .testTag("reset_mannequin_stage_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Ripristina vista 3D",
                        tint = TuscanBronze,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(14.dp)
                    )
                }
            }
        }

        // Main Interactive Stage: Real-Time 3D Mannequin (default) OR Personal Body Photo Overlay
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(410.dp),
            shape = RoundedCornerShape(8.dp),
            color = OpticalWhite,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            if (userBodyPhotoUri == null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Mannequin3DViewport(
                        mannequinModel = mannequinModel,
                        layers = layers,
                        openCoatFront = openCoatFront,
                        resetCameraSignal = reset3DSignal,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (layers.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = OpticalWhite.copy(alpha = 0.90f),
                            border = BorderStroke(0.8.dp, PaleGoldHairline),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Checkroom,
                                    contentDescription = null,
                                    tint = TuscanBronze,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${layers.size} CAPI 3D",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArchitecturalInk
                                )
                            }
                        }
                    }

                    if (isProcessingCutout) {
                        CutoutLoadingOverlay()
                    }
                }
            } else {
                // Personal Full-Body Photo Mode with Draggable ML Kit Cutout Layers
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFDFCF9), Color(0xFFF4EFE6), Color(0xFFEBE4D7))
                            )
                        )
                        .pointerInput(userBodyPhotoUri) {
                            detectTapGestures(onTap = { onSelectLayer(null) })
                        }
                ) {
                    val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    val stageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

                    AsyncImage(
                        model = userBodyPhotoUri,
                        contentDescription = "Silhouette personale",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )

                    val stageDensity = LocalDensity.current
                    SartorialZOrder.forEach { category ->
                        val garment = layers[category] ?: return@forEach
                        val photoUri = garment.photoUri?.takeIf { it.isNotBlank() } ?: return@forEach
                        val slot = bodyPhotoSlotFor(category)
                        val transform = transforms[category] ?: LayerTransform()
                        val isSelected = activeCategory == category
                        val revealTopThroughCoat = category == GarmentCategory.OUTERWEAR &&
                            openCoatFront &&
                            layers.containsKey(GarmentCategory.TOP)

                        val boxW = maxWidth * slot.widthFraction
                        val boxH = maxHeight * slot.heightFraction
                        val baseX = stageWidthPx * slot.centerXFraction - with(stageDensity) { boxW.toPx() } / 2f
                        val baseY = stageHeightPx * slot.centerYFraction - with(stageDensity) { boxH.toPx() } / 2f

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
                                    if (revealTopThroughCoat) {
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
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
                            AnimatedContent(
                                targetState = photoUri,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200))) togetherWith
                                        fadeOut(tween(140))
                                },
                                label = "garment_layer_${category.name}"
                            ) { targetPhotoUri ->
                                AsyncImage(
                                    model = targetPhotoUri,
                                    contentDescription = garment.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (revealTopThroughCoat) {
                                                Modifier.drawWithContent {
                                                    drawContent()
                                                    val vPath = Path().apply {
                                                        moveTo(size.width * 0.38f, 0f)
                                                        lineTo(size.width * 0.62f, 0f)
                                                        cubicTo(
                                                            size.width * 0.59f, size.height * 0.22f,
                                                            size.width * 0.55f, size.height * 0.42f,
                                                            size.width * 0.54f, size.height * 0.88f
                                                        )
                                                        lineTo(size.width * 0.46f, size.height * 0.88f)
                                                        cubicTo(
                                                            size.width * 0.45f, size.height * 0.42f,
                                                            size.width * 0.41f, size.height * 0.22f,
                                                            size.width * 0.38f, 0f
                                                        )
                                                        close()
                                                    }
                                                    drawPath(
                                                        path = vPath,
                                                        color = Color.Black,
                                                        blendMode = BlendMode.DstOut
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        }
                    }

                    if (isProcessingCutout) {
                        CutoutLoadingOverlay()
                    }
                }
            }
        }

        // Precision controls for active cutout layer in personal body photo mode
        val activeGarment = activeCategory?.let { layers[it] }
        if (userBodyPhotoUri != null && activeCategory != null && activeGarment != null) {
            ActiveLayerControlBar(
                category = activeCategory,
                garment = activeGarment,
                onScaleDown = { onTransformLayer(activeCategory, 0f, 0f, 0.90f, 0f) },
                onScaleUp = { onTransformLayer(activeCategory, 0f, 0f, 1.10f, 0f) },
                onRotateLeft = { onTransformLayer(activeCategory, 0f, 0f, 1f, -5f) },
                onRotateRight = { onTransformLayer(activeCategory, 0f, 0f, 1f, 5f) },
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
            shape = RoundedCornerShape(8.dp),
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
                            text = "Scorra i caroselli inferiori per comporre il moodboard flat-lay.",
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
                IconButton(onClick = onScaleDown, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Riduci scala", tint = ArchitecturalInk)
                }
                IconButton(onClick = onScaleUp, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Aumenta scala", tint = ArchitecturalInk)
                }
                IconButton(onClick = onRotateLeft, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.RotateLeft, contentDescription = "Ruota sinistra", tint = ArchitecturalInk)
                }
                IconButton(onClick = onRotateRight, modifier = Modifier.size(48.dp)) {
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
            .background(OpticalWhite.copy(alpha = 0.80f)),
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
