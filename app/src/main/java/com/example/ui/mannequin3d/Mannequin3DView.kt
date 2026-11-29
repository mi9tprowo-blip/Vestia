package com.example.ui.mannequin3d

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze

/**
 * Interactive 360-degree 3D Couture Mannequin viewport powered by Google Filament PBR.
 *
 * Renders the sculpted 3D mannequin and layered garments inside Jetpack Compose via `TextureView`
 * + `UiHelper`, and dynamically extracts and maps saved garment photo textures onto Filament PBR
 * `MaterialInstance`s at runtime.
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
    val controller = remember { FilamentMannequinController() }
    var autoRotate by remember { mutableStateOf(false) }
    var extractedTextures by remember { mutableStateOf<Map<GarmentCategory, Bitmap>>(emptyMap()) }

    // Extract seamless 256x256 fabric texture swatches off the main thread whenever garments/photos change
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

    // Push updated 3D scene & dynamic fabric textures to Filament PBR materials
    LaunchedEffect(mannequinModel, layers, openCoatFront, extractedTextures) {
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
            controller.autoRotate = false
            controller.resetCamera()
        }
    }

    // Sync Filament Choreographer loop and native resources cleanly with Compose & Activity lifecycle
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
                    controller.attachTo(this)
                }
            }
        )

        // Subtle top-left Filament PBR studio badge + live photo texture count
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = OpticalWhite.copy(alpha = 0.90f),
                border = BorderStroke(0.8.dp, PaleGoldHairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ViewInAr,
                        contentDescription = null,
                        tint = TuscanBronze,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "FILAMENT 3D • PBR",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArchitecturalInk
                    )
                }
            }

            if (realTextureCount > 0) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = OpticalWhite.copy(alpha = 0.90f),
                    border = BorderStroke(0.8.dp, AtelierSage.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "$realTextureCount TEXTURE FOTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = AtelierSage,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Bottom-right Auto-Turntable 360° button
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = if (autoRotate) ArchitecturalInk else OpticalWhite.copy(alpha = 0.92f),
            border = BorderStroke(0.9.dp, if (autoRotate) ArchitecturalInk else PaleGoldHairline),
            onClick = { autoRotate = !autoRotate },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .testTag("toggle_3d_turntable_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Autorenew,
                    contentDescription = "Rotazione automatica 360 gradi",
                    tint = if (autoRotate) ChampagneGold else TuscanBronze,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (autoRotate) "STOP 360°" else "GIRA 360°",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (autoRotate) OpticalWhite else ArchitecturalInk
                )
            }
        }
    }
}
