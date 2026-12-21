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
import com.google.android.filament.MaterialInstance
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val FILAMENT_TAG = "FilamentMannequin"
private const val CONVERGE_EPS = 0.02f
private const val ZOOM_EPS = 0.001f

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

private data class BoundTexture(
    val key: String,
    val texture: Texture
)

/**
 * Real-time Google Filament PBR 3D Mannequin renderer integrated with Jetpack Compose via TextureView.
 * Renders on-demand when camera/turntable/scene changes to avoid idle GPU/battery drain, and guards
 * native initialization and texture destruction lifecycle safely.
 */
class FilamentMannequinController(
    private val onInitFailure: ((Throwable) -> Unit)? = null
) {

    companion object {
        @Volatile
        private var nativeInitialized = false

        @Synchronized
        fun ensureInitialized() {
            if (!nativeInitialized) {
                Filament.init()
                Gltfio.init()
                nativeInitialized = true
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
    private var cachedMaterialsByName: Map<String, MaterialInstance> = emptyMap()
    private var defaultWhiteTexture: Texture? = null
    // Keyed by photo/bitmap token instead of holding strong Bitmap references across LruCache evictions
    private val dynamicTextures = mutableMapOf<GarmentCategory, BoundTexture>()

    private val fabricSampler = TextureSampler(
        TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
        TextureSampler.MagFilter.LINEAR,
        TextureSampler.WrapMode.REPEAT
    ).apply {
        anisotropy = 4.0f
    }

    private val flatWhiteSampler = TextureSampler(
        TextureSampler.MinFilter.LINEAR,
        TextureSampler.MagFilter.LINEAR,
        TextureSampler.WrapMode.REPEAT
    )

    private var currentGeometrySignature: String? = null
    private var latestSceneInput: Mannequin3DSceneInput = Mannequin3DSceneInput()
    private var viewportWidth = 1
    private var viewportHeight = 1

    private var targetYaw = 18f
    private var currentYaw = 18f
    private var targetPitch = 5f
    private var currentPitch = 5f
    private var targetZoom = 1.0f
    private var currentZoom = 1.0f

    var autoRotate: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (value) requestRender()
            }
        }

    private var isResumed = false
    private var isDestroyed = false
    private var isRenderScheduled = false
    private var needsRender = true
    private var lastFrameNanos = 0L

    private val rootTransform = FloatArray(16)

    private var choreographer: Choreographer? = null
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            isRenderScheduled = false
            if (isDestroyed || !isResumed) return
            val keepAnimating = renderFrame(frameTimeNanos)
            if (keepAnimating || autoRotate || needsRender) {
                scheduleNextFrame()
            } else {
                lastFrameNanos = 0L
            }
        }
    }

    fun attachTo(textureView: TextureView): Boolean {
        if (isDestroyed) return false
        return try {
            ensureInitialized()
            if (engine == null) {
                initializeEngine()
            }

            val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
                renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: Surface) {
                        val eng = engine ?: return
                        swapChain?.let { old ->
                            eng.destroySwapChain(old)
                            eng.flushAndWait()
                            swapChain = null
                        }
                        swapChain = eng.createSwapChain(surface)
                        requestRender()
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
                        requestRender()
                    }
                }
                attachTo(textureView)
            }
            uiHelper = helper
            syncSceneNow(latestSceneInput)
            requestRender()
            true
        } catch (t: Throwable) {
            Log.e(FILAMENT_TAG, "Unable to initialize Filament 3D engine; falling back to 2D view", t)
            onInitFailure?.invoke(t)
            false
        }
    }

    private fun initializeEngine() {
        val eng = Engine.create()
        val rend = eng.createRenderer()
        val scn = eng.createScene()
        val vw = eng.createView()

        val camEntity = EntityManager.get().create()
        val cam = eng.createCamera(camEntity)
        cam.setExposure(16.0f, 1.0f / 125.0f, 100.0f)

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

        val studioSh = floatArrayOf(
            0.84f, 0.81f, 0.77f,
            0.20f, 0.19f, 0.17f,
            0.16f, 0.15f, 0.14f,
            0.06f, 0.05f, 0.04f,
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

        addDirectionalLight(eng, scn, 1.00f, 0.98f, 0.94f, 70_000f, -0.45f, -0.55f, -0.70f)
        addDirectionalLight(eng, scn, 0.92f, 0.95f, 1.00f, 34_000f, 0.65f, -0.25f, -0.72f)
        addDirectionalLight(eng, scn, 1.00f, 0.94f, 0.84f, 42_000f, 0.18f, -0.35f, 0.92f)

        val provider = UbershaderProvider(eng)
        val aLoader = AssetLoader(eng, provider, EntityManager.get())
        val rLoader = ResourceLoader(eng)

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
            requestRender()
        }
    }

    fun addRotationDelta(deltaYaw: Float, deltaPitch: Float) {
        targetYaw = (targetYaw + deltaYaw) % 360f
        targetPitch = (targetPitch + deltaPitch).coerceIn(-20f, 24f)
        requestRender()
    }

    fun applyZoomFactor(factor: Float) {
        targetZoom = (targetZoom * factor).coerceIn(0.76f, 1.55f)
        requestRender()
    }

    fun resetCamera() {
        targetYaw = 18f
        targetPitch = 5f
        targetZoom = 1.0f
        requestRender()
    }

    fun requestRender() {
        needsRender = true
        if (isResumed && !isDestroyed) {
            scheduleNextFrame()
        }
    }

    private fun scheduleNextFrame() {
        if (isRenderScheduled || isDestroyed || !isResumed) return
        val ch = choreographer ?: Choreographer.getInstance().also { choreographer = it }
        isRenderScheduled = true
        ch.postFrameCallback(frameCallback)
    }

    fun resume() {
        if (isDestroyed || isResumed) return
        isResumed = true
        lastFrameNanos = 0L
        requestRender()
    }

    fun pause() {
        isResumed = false
        isRenderScheduled = false
        choreographer?.removeFrameCallback(frameCallback)
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        pause()

        uiHelper?.detach()
        uiHelper = null

        val eng = engine ?: return
        try {
            eng.flushAndWait()
        } catch (_: Throwable) {
            // Best-effort flush before teardown
        }

        currentAsset?.let { asset ->
            scene?.removeEntities(asset.entities)
            assetLoader?.destroyAsset(asset)
        }
        currentAsset = null
        cachedMaterialsByName = emptyMap()

        dynamicTextures.values.forEach { bound -> eng.destroyTexture(bound.texture) }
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
                // Rebind white texture before destroying asset/textures to avoid dangling references
                val whiteTex = defaultWhiteTexture
                if (whiteTex != null && cachedMaterialsByName.isNotEmpty()) {
                    cachedMaterialsByName.values.forEach { mat ->
                        mat.setParameter("baseColorMap", whiteTex, flatWhiteSampler)
                    }
                }
                currentAsset?.let { oldAsset ->
                    scn.removeEntities(oldAsset.entities)
                    aLoader.destroyAsset(oldAsset)
                }
                currentAsset = null
                cachedMaterialsByName = emptyMap()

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
                    cachedMaterialsByName = newAsset.instance.materialInstances.associateBy { it.name }
                    currentGeometrySignature = geomSig
                } else {
                    Log.w(FILAMENT_TAG, "AssetLoader returned null for runtime mannequin GLB")
                }
            } catch (e: Exception) {
                Log.e(FILAMENT_TAG, "Failed rebuilding Filament mannequin asset", e)
                return
            }
        }

        applyGarmentMaterials(eng, input)
    }

    private fun applyGarmentMaterials(eng: Engine, input: Mannequin3DSceneInput) {
        if (currentAsset == null) return
        val whiteTex = defaultWhiteTexture ?: return

        // Destroy stale textures safely after unbinding any removed categories
        val staleCategories = dynamicTextures.keys.filter { !input.layers.containsKey(it) }
        staleCategories.forEach { cat ->
            val matName = RuntimeGlbBuilder.materialNameFor(cat)
            cachedMaterialsByName[matName]?.setParameter("baseColorMap", whiteTex, flatWhiteSampler)
            dynamicTextures.remove(cat)?.texture?.let { eng.destroyTexture(it) }
        }

        input.layers.forEach { (category, layerInput) ->
            val matName = RuntimeGlbBuilder.materialNameFor(category)
            val matInstance = cachedMaterialsByName[matName] ?: return@forEach

            val (roughness, metallic) = RuntimeGlbBuilder.fabricPbrParams(layerInput.garment, category)
            matInstance.setParameter("roughnessFactor", roughness)
            matInstance.setParameter("metallicFactor", metallic)

            val bitmap = layerInput.textureBitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            if (bitmap != null) {
                val texKey = "${layerInput.garment.id}:${layerInput.garment.photoUri}:${System.identityHashCode(bitmap)}"
                val existing = dynamicTextures[category]
                if (existing != null && existing.key == texKey) {
                    matInstance.setParameter("baseColorMap", existing.texture, fabricSampler)
                    matInstance.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                } else {
                    // Create & bind new texture BEFORE destroying previous handle (prevents dangling references)
                    val newTex = createTextureFromBitmap(eng, bitmap)
                    if (newTex != null) {
                        matInstance.setParameter("baseColorMap", newTex, fabricSampler)
                        matInstance.setParameter("baseColorFactor", 1.0f, 1.0f, 1.0f, 1.0f)
                        val old = dynamicTextures.put(category, BoundTexture(texKey, newTex))
                        old?.texture?.let { eng.destroyTexture(it) }
                    } else {
                        bindSolidColor(eng, category, matInstance, whiteTex, layerInput.garment.colorHex)
                    }
                }
            } else {
                bindSolidColor(eng, category, matInstance, whiteTex, layerInput.garment.colorHex)
            }
        }
    }

    private fun bindSolidColor(
        eng: Engine,
        category: GarmentCategory,
        matInstance: MaterialInstance,
        whiteTex: Texture,
        colorHex: String
    ) {
        val linearRgb = RuntimeGlbBuilder.hexToLinearRgb(colorHex)
        matInstance.setParameter("baseColorMap", whiteTex, flatWhiteSampler)
        matInstance.setParameter("baseColorFactor", linearRgb[0], linearRgb[1], linearRgb[2], 1.0f)
        dynamicTextures.remove(category)?.texture?.let { eng.destroyTexture(it) }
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

    /**
     * Returns true if another frame is needed to continue smoothing camera or turntable motion.
     */
    private fun renderFrame(frameTimeNanos: Long): Boolean {
        val eng = engine ?: return false
        val rend = renderer ?: return false
        val vw = view ?: return false
        val cam = camera ?: return false
        val sc = swapChain ?: return false
        val helper = uiHelper ?: return false

        if (!helper.isReadyToRender) return false

        needsRender = false
        val dtSec = if (lastFrameNanos == 0L) {
            1f / 60f
        } else {
            ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        }
        lastFrameNanos = frameTimeNanos

        if (autoRotate) {
            targetYaw = (targetYaw + dtSec * 28f) % 360f
        }

        val yawDiff = shortestAngleDelta(currentYaw, targetYaw)
        val pitchDiff = targetPitch - currentPitch
        val zoomDiff = targetZoom - currentZoom

        val lerp = (dtSec * 12f).coerceIn(0.08f, 0.35f)
        currentYaw = if (abs(yawDiff) < CONVERGE_EPS) targetYaw else currentYaw + yawDiff * lerp
        currentPitch = if (abs(pitchDiff) < CONVERGE_EPS) targetPitch else currentPitch + pitchDiff * lerp
        currentZoom = if (abs(zoomDiff) < ZOOM_EPS) targetZoom else currentZoom + zoomDiff * lerp

        currentAsset?.let { asset ->
            val tm = eng.transformManager
            val rootInstance = tm.getInstance(asset.root)
            if (rootInstance != 0) {
                Matrix.setIdentityM(rootTransform, 0)
                Matrix.rotateM(rootTransform, 0, currentYaw, 0f, 1f, 0f)
                tm.setTransform(rootInstance, rootTransform)
            }
        }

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

        val stillMoving = abs(shortestAngleDelta(currentYaw, targetYaw)) >= CONVERGE_EPS ||
            abs(targetPitch - currentPitch) >= CONVERGE_EPS ||
            abs(targetZoom - currentZoom) >= ZOOM_EPS
        return autoRotate || stillMoving
    }

    private fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }
}
