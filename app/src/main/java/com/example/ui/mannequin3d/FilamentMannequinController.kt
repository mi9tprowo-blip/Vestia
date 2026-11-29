package com.example.ui.mannequin3d

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.Matrix
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.TextureHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FILAMENT_TAG = "FilamentMannequin"

data class Garment3DLayerInput(
    val category: GarmentCategory,
    val garment: Garment,
    val textureBitmap: Bitmap?
)

data class Mannequin3DSceneInput(
    val mannequinModel: MannequinModel = MannequinModel.FEMME,
    val openCoatFront: Boolean = true,
    val layers: Map<GarmentCategory, Garment3DLayerInput> = emptyMap()
)

/**
 * Real-time Google Filament PBR 3D Mannequin renderer integrated with Jetpack Compose via TextureView.
 *
 * Features:
 * - Procedural glTF 2.0 (.glb) mannequin & layered garment geometry loaded through `gltfio` + `UbershaderProvider`
 * - Dynamic runtime texture mapping of saved garment photos onto Filament PBR `MaterialInstance`s (`baseColorMap`)
 * - Warm Milanese atelier studio lighting (3-band SH IndirectLight + 3 directional lights + Filmic tone mapping)
 * - Smooth damped 360-degree turntable rotation, vertical pitch tilt, and pinch zoom
 */
class FilamentMannequinController {

    companion object {
        private val nativeInitialized = AtomicBoolean(false)

        fun ensureInitialized() {
            if (nativeInitialized.compareAndSet(false, true)) {
                Filament.init()
                Gltfio.init()
            }
        }
    }

    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity: Int = 0
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null
    private var colorGrading: ColorGrading? = null
    private var skybox: Skybox? = null
    private var indirectLight: IndirectLight? = null
    private val lightEntities = mutableListOf<Int>()

    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var currentAsset: FilamentAsset? = null
    private var defaultWhiteTexture: Texture? = null
    private val dynamicTextures = mutableMapOf<GarmentCategory, Pair<Bitmap, Texture>>()

    private val fabricSampler = TextureSampler(
        TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
        TextureSampler.MagFilter.LINEAR,
        TextureSampler.WrapMode.REPEAT
    ).apply {
        anisotropy = 4.0f
    }

    private var currentGeometrySignature: String? = null
    private var latestSceneInput: Mannequin3DSceneInput = Mannequin3DSceneInput()
    private var viewportWidth = 1
    private var viewportHeight = 1

    // Smoothly damped turntable & camera orbit state
    private var targetYaw = 18f
    private var currentYaw = 18f
    private var targetPitch = 5f
    private var currentPitch = 5f
    private var targetZoom = 1.0f
    private var currentZoom = 1.0f

    var autoRotate: Boolean = false

    private var isResumed = false
    private var isDestroyed = false
    private var lastFrameNanos = 0L

    private val rootTransform = FloatArray(16)

    private val choreographer = Choreographer.getInstance()
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isDestroyed || !isResumed) return
            choreographer.postFrameCallback(this)
            renderFrame(frameTimeNanos)
        }
    }

    fun attachTo(textureView: TextureView) {
        if (isDestroyed) return
        ensureInitialized()

        if (engine == null) {
            initializeEngine()
        }

        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    val eng = engine ?: return
                    swapChain?.let { eng.destroySwapChain(it) }
                    swapChain = eng.createSwapChain(surface)
                }

                override fun onDetachedFromSurface() {
                    val eng = engine ?: return
                    swapChain?.let {
                        eng.destroySwapChain(it)
                        eng.flushAndWait()
                        swapChain = null
                    }
                }

                override fun onResized(width: Int, height: Int) {
                    viewportWidth = width.coerceAtLeast(1)
                    viewportHeight = height.coerceAtLeast(1)
                    view?.viewport = Viewport(0, 0, viewportWidth, viewportHeight)
                    updateCameraProjection()
                }
            }
            attachTo(textureView)
        }
        uiHelper = helper

        // Apply latest scene input immediately once engine is ready
        syncSceneNow(latestSceneInput)
    }

    private fun initializeEngine() {
        val eng = Engine.create()
        val rend = eng.createRenderer()
        val scn = eng.createScene()
        val vw = eng.createView()

        val camEntity = EntityManager.get().create()
        val cam = eng.createCamera(camEntity)
        cam.setExposure(16.0f, 1.0f / 125.0f, 100.0f)

        // Filmic tone mapping for rich couture shadows & crisp alabaster studio highlights
        val grading = ColorGrading.Builder()
            .toneMapping(ColorGrading.ToneMapping.FILMIC)
            .build(eng)

        vw.scene = scn
        vw.camera = cam
        vw.colorGrading = grading
        vw.antiAliasing = View.AntiAliasing.FXAA
        vw.dithering = View.Dithering.TEMPORAL

        // Warm Alabaster (#F5F1E8) Milanese Atelier Skybox (linear RGB)
        val sky = Skybox.Builder()
            .color(0.918f, 0.884f, 0.816f, 1.0f)
            .build(eng)
        scn.skybox = sky

        // 3-band Spherical Harmonics warm bright gallery IBL (zero external .ktx file needed)
        val studioSh = floatArrayOf(
            // Band 0 (DC ambient)
            0.84f, 0.81f, 0.77f,
            // Band 1 (Y, Z, X gradients)
            0.20f, 0.19f, 0.17f,
            0.16f, 0.15f, 0.14f,
            0.06f, 0.05f, 0.04f,
            // Band 2 (subtle sculpted bounce)
            0.02f, 0.02f, 0.02f,
            0.03f, 0.03f, 0.02f,
            0.05f, 0.05f, 0.04f,
            0.02f, 0.02f, 0.02f,
            0.03f, 0.03f, 0.02f
        )
        val ibl = IndirectLight.Builder()
            .irradiance(3, studioSh)
            .intensity(28_000f)
            .build(eng)
        scn.indirectLight = ibl

        // Three-point Couture Studio Lighting (Key, Fill, Champagne Rim)
        addDirectionalLight(
            eng = eng,
            scn = scn,
            r = 1.00f, g = 0.98f, b = 0.94f,
            intensity = 70_000f,
            dx = -0.45f, dy = -0.55f, dz = -0.70f
        )
        addDirectionalLight(
            eng = eng,
            scn = scn,
            r = 0.92f, g = 0.95f, b = 1.00f,
            intensity = 34_000f,
            dx = 0.65f, dy = -0.25f, dz = -0.72f
        )
        addDirectionalLight(
            eng = eng,
            scn = scn,
            r = 1.00f, g = 0.94f, b = 0.84f,
            intensity = 42_000f,
            dx = 0.18f, dy = -0.35f, dz = 0.92f
        )

        val provider = UbershaderProvider(eng)
        val aLoader = AssetLoader(eng, provider, EntityManager.get())
        val rLoader = ResourceLoader(eng)

        // Default 2x2 opaque white texture used when a garment only has a color swatch (no photo yet)
        val whiteBmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val whiteTex = Texture.Builder()
            .width(2)
            .height(2)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.SRGB8_A8)
            .levels(1)
            .build(eng)
        TextureHelper.setBitmap(eng, whiteTex, 0, whiteBmp)
        whiteBmp.recycle()

        engine = eng
        renderer = rend
        scene = scn
        view = vw
        camera = cam
        cameraEntity = camEntity
        colorGrading = grading
        skybox = sky
        indirectLight = ibl
        materialProvider = provider
        assetLoader = aLoader
        resourceLoader = rLoader
        defaultWhiteTexture = whiteTex
    }

    private fun addDirectionalLight(
        eng: Engine,
        scn: Scene,
        r: Float, g: Float, b: Float,
        intensity: Float,
        dx: Float, dy: Float, dz: Float
    ) {
        val entity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(r, g, b)
            .intensity(intensity)
            .direction(dx, dy, dz)
            .castShadows(false)
            .build(eng, entity)
        scn.addEntity(entity)
        lightEntities.add(entity)
    }

    fun updateScene(input: Mannequin3DSceneInput) {
        latestSceneInput = input
        if (engine != null && !isDestroyed) {
            syncSceneNow(input)
        }
    }

    fun addRotationDelta(deltaYaw: Float, deltaPitch: Float) {
        targetYaw = (targetYaw + deltaYaw) % 360f
        targetPitch = (targetPitch + deltaPitch).coerceIn(-20f, 24f)
    }

    fun applyZoomFactor(factor: Float) {
        targetZoom = (targetZoom * factor).coerceIn(0.76f, 1.55f)
    }

    fun resetCamera() {
        targetYaw = 18f
        targetPitch = 5f
        targetZoom = 1.0f
    }

    fun resume() {
        if (isDestroyed || isResumed) return
        isResumed = true
        lastFrameNanos = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    fun pause() {
        isResumed = false
        choreographer.removeFrameCallback(frameCallback)
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        pause()

        uiHelper?.detach()
        uiHelper = null

        val eng = engine ?: return

        currentAsset?.let { asset ->
            scene?.removeEntities(asset.entities)
            assetLoader?.destroyAsset(asset)
        }
        currentAsset = null

        dynamicTextures.values.forEach { (_, tex) -> eng.destroyTexture(tex) }
        dynamicTextures.clear()

        defaultWhiteTexture?.let { eng.destroyTexture(it) }
        defaultWhiteTexture = null

        resourceLoader?.destroy()
        resourceLoader = null
        assetLoader?.destroy()
        assetLoader = null
        materialProvider?.destroyMaterials()
        materialProvider?.destroy()
        materialProvider = null

        lightEntities.forEach { entity ->
            scene?.removeEntity(entity)
            eng.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
        lightEntities.clear()

        indirectLight?.let { eng.destroyIndirectLight(it) }
        indirectLight = null
        skybox?.let { eng.destroySkybox(it) }
        skybox = null
        colorGrading?.let { eng.destroyColorGrading(it) }
        colorGrading = null

        swapChain?.let { eng.destroySwapChain(it) }
        swapChain = null

        if (cameraEntity != 0) {
            eng.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            cameraEntity = 0
        }
        camera = null

        view?.let { eng.destroyView(it) }
        view = null
        scene?.let { eng.destroyScene(it) }
        scene = null
        renderer?.let { eng.destroyRenderer(it) }
        renderer = null

        eng.destroy()
        engine = null
    }

    private fun syncSceneNow(input: Mannequin3DSceneInput) {
        val eng = engine ?: return
        val scn = scene ?: return
        val aLoader = assetLoader ?: return
        val rLoader = resourceLoader ?: return

        val geomSig = computeGeometrySignature(input)
        if (geomSig != currentGeometrySignature || currentAsset == null) {
            try {
                // Remove & destroy previous Filament asset cleanly
                currentAsset?.let { oldAsset ->
                    scn.removeEntities(oldAsset.entities)
                    aLoader.destroyAsset(oldAsset)
                }
                currentAsset = null

                // Pack procedural mannequin + active garment meshes into in-memory GLB
                val garmentMap = input.layers.mapValues { it.value.garment }
                val glbBuffer = RuntimeGlbBuilder.buildMannequinGlb(
                    model = input.mannequinModel,
                    layers = garmentMap,
                    openCoatFront = input.openCoatFront
                )

                val newAsset = aLoader.createAsset(glbBuffer)
                if (newAsset != null) {
                    rLoader.loadResources(newAsset)
                    newAsset.releaseSourceData()
                    scn.addEntities(newAsset.entities)
                    currentAsset = newAsset
                    currentGeometrySignature = geomSig
                } else {
                    Log.w(FILAMENT_TAG, "AssetLoader returned null for runtime mannequin GLB")
                }
            } catch (e: Exception) {
                Log.e(FILAMENT_TAG, "Failed rebuilding Filament mannequin asset", e)
                return
            }
        }

        // Dynamically map saved garment textures & PBR materials onto the active Filament meshes
        applyGarmentMaterials(eng, input)
    }

    private fun applyGarmentMaterials(eng: Engine, input: Mannequin3DSceneInput) {
        val asset = currentAsset ?: return
        val whiteTex = defaultWhiteTexture ?: return

        val materialsByName = asset.instance.materialInstances.associateBy { it.name }

        // Destroy textures for categories that are no longer active
        val staleCategories = dynamicTextures.keys.filter { !input.layers.containsKey(it) }
        staleCategories.forEach { cat ->
            dynamicTextures.remove(cat)?.second?.let { eng.destroyTexture(it) }
        }

        input.layers.forEach { (category, layerInput) ->
            val matName = RuntimeGlbBuilder.materialNameFor(category)
            val matInstance = materialsByName[matName] ?: return@forEach

            val (roughness, metallic) = RuntimeGlbBuilder.fabricPbrParams(layerInput.garment, category)
            matInstance.setParameter("roughnessFactor", roughness)
            matInstance.setParameter("metallicFactor", metallic)

            val bitmap = layerInput.textureBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            if (bitmap != null) {
                val existing = dynamicTextures[category]
                val filamentTexture = if (existing != null && existing.first === bitmap) {
                    existing.second
                } else {
                    existing?.second?.let { eng.destroyTexture(it) }
                    val newTex = createTextureFromBitmap(eng, bitmap)
                    if (newTex != null) {
                        dynamicTextures[category] = bitmap to newTex
                    }
                    newTex
                }

                if (filamentTexture != null) {
                    matInstance.setParameter("baseColorMap", filamentTexture, fabricSampler)
                    // Neutral white multiplier so the real photo texture colors shine through faithfully
                    matInstance.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                }
            } else {
                // No photo yet: bind clean 2x2 white map and tint with physically accurate linear garment color
                dynamicTextures.remove(category)?.second?.let { eng.destroyTexture(it) }
                val linearRgb = RuntimeGlbBuilder.hexToLinearRgb(layerInput.garment.colorHex)
                matInstance.setParameter("baseColorMap", whiteTex, fabricSampler)
                matInstance.setParameter("baseColorFactor", linearRgb[0], linearRgb[1], linearRgb[2], 1.0f)
            }
        }
    }

    private fun createTextureFromBitmap(eng: Engine, bitmap: Bitmap): Texture? {
        return try {
            val tex = Texture.Builder()
                .width(bitmap.width)
                .height(bitmap.height)
                .sampler(Texture.Sampler.SAMPLER_2D)
                .format(Texture.InternalFormat.SRGB8_A8)
                .levels(0xff)
                .build(eng)
            TextureHelper.setBitmap(eng, tex, 0, bitmap)
            tex.generateMipmaps(eng)
            tex
        } catch (e: Exception) {
            Log.w(FILAMENT_TAG, "Failed uploading dynamic garment Bitmap to Filament Texture", e)
            null
        }
    }

    private fun computeGeometrySignature(input: Mannequin3DSceneInput): String {
        val sb = StringBuilder()
        sb.append(input.mannequinModel.name).append('|').append(input.openCoatFront)
        GarmentCategory.entries.forEach { cat ->
            val g = input.layers[cat]?.garment
            if (g != null) {
                val styleKey = when (cat) {
                    GarmentCategory.TOP -> {
                        val turtle = g.name.contains("dolcevita", true) || g.subcategory.contains("dolcevita", true)
                        val short = g.name.contains("t-shirt", true) || g.name.contains("maglietta", true) ||
                            g.name.contains("polo", true) || g.subcategory.contains("maglietta", true) ||
                            g.thermalWeight <= 2
                        "T_${turtle}_${short}"
                    }
                    GarmentCategory.OUTERWEAR -> {
                        val longCoat = g.name.contains("cappotto", true) || g.name.contains("trench", true) ||
                            g.subcategory.contains("cappotto", true) || g.thermalWeight >= 4
                        "O_${longCoat}"
                    }
                    GarmentCategory.BOTTOM -> {
                        val skirt = g.name.contains("gonna", true) || g.subcategory.contains("gonna", true) ||
                            g.name.contains("skirt", true)
                        "B_${skirt}"
                    }
                    GarmentCategory.SHOES -> "S"
                    GarmentCategory.ACCESSORIES -> {
                        val scarf = g.name.contains("sciarpa", true) || g.name.contains("foulard", true) ||
                            g.subcategory.contains("sciarpa", true)
                        "A_${scarf}"
                    }
                }
                sb.append('|').append(cat.name).append(':').append(styleKey)
            }
        }
        return sb.toString()
    }

    private fun updateCameraProjection() {
        val cam = camera ?: return
        val aspect = viewportWidth.toDouble() / viewportHeight.coerceAtLeast(1).toDouble()
        cam.setProjection(36.0, aspect, 0.1, 20.0, Camera.Fov.VERTICAL)
    }

    private fun renderFrame(frameTimeNanos: Long) {
        val eng = engine ?: return
        val rend = renderer ?: return
        val vw = view ?: return
        val cam = camera ?: return
        val sc = swapChain ?: return
        val helper = uiHelper ?: return

        if (!helper.isReadyToRender) return

        val dtSec = if (lastFrameNanos == 0L) {
            1f / 60f
        } else {
            ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        }
        lastFrameNanos = frameTimeNanos

        if (autoRotate) {
            targetYaw = (targetYaw + dtSec * 28f) % 360f
        }

        // Smooth critically-damped interpolation for silky turntable & camera feel
        val lerp = (dtSec * 12f).coerceIn(0.08f, 0.35f)
        currentYaw += shortestAngleDelta(currentYaw, targetYaw) * lerp
        currentPitch += (targetPitch - currentPitch) * lerp
        currentZoom += (targetZoom - currentZoom) * lerp

        // Rotate the mannequin turntable around Y so studio key & rim lights glide across fabrics
        currentAsset?.let { asset ->
            val tm = eng.transformManager
            val rootInstance = tm.getInstance(asset.root)
            if (rootInstance != 0) {
                Matrix.setIdentityM(rootTransform, 0)
                Matrix.rotateM(rootTransform, 0, currentYaw, 0f, 1f, 0f)
                tm.setTransform(rootInstance, rootTransform)
            }
        }

        // Position camera smoothly on pitch arc & zoom distance
        val distance = (3.28 / currentZoom.toDouble())
        val pitchRad = currentPitch.toDouble() * PI / 180.0
        val centerY = -0.02
        val eyeY = centerY + sin(pitchRad) * distance
        val eyeZ = cos(pitchRad) * distance
        cam.lookAt(
            0.0, eyeY, eyeZ,
            0.0, centerY, 0.0,
            0.0, 1.0, 0.0
        )

        if (rend.beginFrame(sc, frameTimeNanos)) {
            rend.render(vw)
            rend.endFrame()
        }
    }

    private fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }
}
