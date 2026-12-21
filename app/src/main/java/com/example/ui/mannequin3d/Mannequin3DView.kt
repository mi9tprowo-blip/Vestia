package com.example.ui.mannequin3d

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import com.example.ui.theme.AtelierSage

/**
 * Interactive 360-degree 3D Couture Mannequin viewport powered by Google Filament PBR,
 * with graceful fallback if OpenGL/Filament cannot initialize on a given device.
 */
@Composable
fun Mannequin3DViewport(
    mannequinModel: MannequinModel,
    layers: Map<GarmentCategory, Garment>,
    openCoatFront: Boolean,
    resetCameraSignal: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var initFailed by remember { mutableStateOf(false) }
    val controller = remember {
        FilamentMannequinController(onInitFailure = { initFailed = true })
    }
    var autoRotate by remember { mutableStateOf(false) }
    var extractedTextures by remember { mutableStateOf<Map<GarmentCategory, Bitmap>>(emptyMap()) }

    val colorScheme = MaterialTheme.colorScheme

    val photoSignature = remember(layers) {
        layers.entries
            .sortedBy { it.key.ordinal }
            .joinToString("|") { "${it.key}:${it.value.id}:${it.value.photoUri}" }
    }
    LaunchedEffect(photoSignature) {
        val nextTextures = mutableMapOf<GarmentCategory, Bitmap>()
        layers.forEach { (category, garment) ->
            val uri = garment.photoUri
            if (!uri.isNullOrBlank()) {
                val bmp = FabricTextureExtractor.extractFabricTexture(context, uri)
                if (bmp != null) {
                    nextTextures[category] = bmp
                }
            }
        }
        extractedTextures = nextTextures
    }

    LaunchedEffect(mannequinModel, layers, openCoatFront, extractedTextures) {
        if (initFailed) return@LaunchedEffect
        val layerInputs = layers.mapValues { (cat, garment) ->
            Garment3DLayerInput(
                category = cat,
                garment = garment,
                textureBitmap = extractedTextures[cat]
            )
        }
        controller.updateScene(
            Mannequin3DSceneInput(
                mannequinModel = mannequinModel,
                openCoatFront = openCoatFront,
                layers = layerInputs
            )
        )
    }

    LaunchedEffect(autoRotate) {
        controller.autoRotate = autoRotate
    }

    LaunchedEffect(resetCameraSignal) {
        if (resetCameraSignal > 0) {
            autoRotate = false
            controller.resetCamera()
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.resume()
                Lifecycle.Event.ON_PAUSE -> controller.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.resume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    if (initFailed) {
        Mannequin3DFallbackCard(
            mannequinModel = mannequinModel,
            layers = layers,
            modifier = modifier
        )
        return
    }

    val realTextureCount = extractedTextures.size

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (autoRotate && (pan.x != 0f || pan.y != 0f)) {
                        autoRotate = false
                    }
                    controller.addRotationDelta(
                        deltaYaw = pan.x * 0.48f,
                        deltaPitch = pan.y * 0.14f
                    )
                    if (zoom != 1f) {
                        controller.applyZoomFactor(zoom)
                    }
                }
            }
            .testTag("mannequin_3d_viewport")
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = true
                    if (!controller.attachTo(this)) {
                        initFailed = true
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(0.8.dp, colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ViewInAr,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "ATELIER 3D",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurface
                    )
                }
            }

            if (realTextureCount > 0) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = colorScheme.surface.copy(alpha = 0.90f),
                    border = BorderStroke(0.8.dp, AtelierSage.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "$realTextureCount TESSUTI FOTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = AtelierSage,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = if (autoRotate) colorScheme.primary else colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(0.9.dp, if (autoRotate) colorScheme.primary else colorScheme.outline),
            onClick = { autoRotate = !autoRotate },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .defaultMinSize(minHeight = 40.dp)
                .testTag("toggle_3d_turntable_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Autorenew,
                    contentDescription = "Rotazione automatica 360 gradi",
                    tint = if (autoRotate) colorScheme.tertiary else colorScheme.secondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (autoRotate) "STOP 360°" else "GIRA 360°",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (autoRotate) colorScheme.onPrimary else colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun Mannequin3DFallbackCard(
    mannequinModel: MannequinModel,
    layers: Map<GarmentCategory, Garment>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxSize(),
        color = colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.ViewInAr,
                contentDescription = null,
                tint = colorScheme.secondary,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "Anteprima Palette ${mannequinModel.labelIt}",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                text = "Il motore 3D non è disponibile su questo dispositivo. Può comunque comporre l'outfit in Flat-Lay o Crea Outfit.",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
            )
            if (layers.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    layers.values.forEach { garment ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                        )
                    }
                }
            }
        }
    }
}
