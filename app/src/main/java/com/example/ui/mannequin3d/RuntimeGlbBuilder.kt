package com.example.ui.mannequin3d

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.MannequinModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Packs the procedural 3D mannequin and active layered garment meshes into a standards-compliant
 * in-memory glTF 2.0 binary (.glb) buffer for Google Filament's gltfio + UbershaderProvider.
 *
 * Every garment material declares a placeholder 2x2 white PNG `baseColorTexture` so Filament's
 * UbershaderProvider automatically enables `baseColorMap` sampling on each garment MaterialInstance,
 * allowing zero-latency dynamic runtime texture swapping from saved garment photos.
 */
object RuntimeGlbBuilder {

    const val MATERIAL_PEDESTAL = "mat_pedestal"
    const val MATERIAL_BODY = "mat_body"

    fun materialNameFor(category: GarmentCategory): String = when (category) {
        GarmentCategory.TOP -> "mat_top"
        GarmentCategory.OUTERWEAR -> "mat_outerwear"
        GarmentCategory.BOTTOM -> "mat_bottom"
        GarmentCategory.SHOES -> "mat_shoes"
        GarmentCategory.ACCESSORIES -> "mat_accessories"
    }

    private data class GlbPart(
        val nodeName: String,
        val materialName: String,
        val mesh: Mesh3D,
        val baseColorLinear: FloatArray,
        val metallic: Float,
        val roughness: Float,
        val doubleSided: Boolean,
        val bindBaseColorTexture: Boolean
    )

    private val placeholderWhitePngBytes: ByteArray by lazy {
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        out.toByteArray()
    }

    /**
     * Converts a hex string (e.g. "#2B2D42") to linear RGB floats for physically accurate Filament PBR.
     */
    fun hexToLinearRgb(hex: String): FloatArray {
        val argb = try {
            Color.parseColor(hex.trim())
        } catch (_: Exception) {
            Color.parseColor("#8A7E72")
        }
        return floatArrayOf(
            srgbToLinear(((argb ushr 16) and 0xFF) / 255f),
            srgbToLinear(((argb ushr 8) and 0xFF) / 255f),
            srgbToLinear((argb and 0xFF) / 255f)
        )
    }

    /**
     * Infers physically plausible PBR roughness & metallic values from garment fabric metadata.
     */
    fun fabricPbrParams(garment: Garment, category: GarmentCategory): Pair<Float, Float> {
        val text = "${garment.fabric} ${garment.name} ${garment.subcategory}".lowercase()
        return when {
            text.contains("seta") || text.contains("silk") || text.contains("raso") -> 0.34f to 0.04f
            text.contains("pelle") || text.contains("leather") || text.contains("cuoio") -> 0.38f to 0.06f
            text.contains("cashmere") || text.contains("lana") || text.contains("wool") || text.contains("feltro") -> 0.88f to 0.0f
            text.contains("denim") || text.contains("jeans") || text.contains("lino") || text.contains("cotone") -> 0.80f to 0.0f
            category == GarmentCategory.SHOES -> 0.40f to 0.05f
            category == GarmentCategory.ACCESSORIES -> 0.42f to 0.14f
            else -> 0.74f to 0.0f
        }
    }

    private fun srgbToLinear(c: Float): Float {
        return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    /**
     * Builds the complete glTF 2.0 binary (.glb) buffer for the given mannequin model and active garment layers.
     */
    fun buildMannequinGlb(
        model: MannequinModel,
        layers: Map<GarmentCategory, Garment>,
        openCoatFront: Boolean
    ): ByteBuffer {
        val parts = mutableListOf<GlbPart>()

        // 1. Travertine Atelier Pedestal
        parts.add(
            GlbPart(
                nodeName = "pedestal",
                materialName = MATERIAL_PEDESTAL,
                mesh = MannequinMeshBuilder.buildPedestal(),
                baseColorLinear = floatArrayOf(
                    srgbToLinear(0.87f),
                    srgbToLinear(0.83f),
                    srgbToLinear(0.77f)
                ),
                metallic = 0.05f,
                roughness = 0.44f,
                doubleSided = false,
                bindBaseColorTexture = false
            )
        )

        // 2. Sculpted Italian Linen / Plaster Couture Mannequin Body
        parts.add(
            GlbPart(
                nodeName = "mannequin_body",
                materialName = MATERIAL_BODY,
                mesh = MannequinMeshBuilder.buildMannequinBody(model),
                baseColorLinear = floatArrayOf(
                    srgbToLinear(0.90f),
                    srgbToLinear(0.86f),
                    srgbToLinear(0.80f)
                ),
                metallic = 0.0f,
                roughness = 0.64f,
                doubleSided = false,
                bindBaseColorTexture = false
            )
        )

        // 3. Active Layered Garment Meshes in deterministic anatomical order
        val orderedCategories = listOf(
            GarmentCategory.SHOES,
            GarmentCategory.BOTTOM,
            GarmentCategory.TOP,
            GarmentCategory.OUTERWEAR,
            GarmentCategory.ACCESSORIES
        )

        for (category in orderedCategories) {
            val garment = layers[category] ?: continue
            val mesh = when (category) {
                GarmentCategory.TOP -> MannequinMeshBuilder.buildTopMesh(model, garment)
                GarmentCategory.OUTERWEAR -> MannequinMeshBuilder.buildOuterwearMesh(model, garment, openCoatFront)
                GarmentCategory.BOTTOM -> MannequinMeshBuilder.buildBottomMesh(model, garment)
                GarmentCategory.SHOES -> MannequinMeshBuilder.buildShoesMesh(model)
                GarmentCategory.ACCESSORIES -> MannequinMeshBuilder.buildAccessoryMesh(model, garment)
            }
            val (roughness, metallic) = fabricPbrParams(garment, category)
            parts.add(
                GlbPart(
                    nodeName = "garment_${category.name.lowercase()}",
                    materialName = materialNameFor(category),
                    mesh = mesh,
                    baseColorLinear = hexToLinearRgb(garment.colorHex),
                    metallic = metallic,
                    roughness = roughness,
                    doubleSided = true,
                    bindBaseColorTexture = true
                )
            )
        }

        return serializePartsToGlb(parts)
    }

    private fun serializePartsToGlb(parts: List<GlbPart>): ByteBuffer {
        val binStream = ByteArrayOutputStream(128 * 1024)
        val bufferViews = JSONArray()
        val accessors = JSONArray()
        val materials = JSONArray()
        val meshes = JSONArray()
        val nodes = JSONArray()
        val sceneNodeIndices = JSONArray()

        fun padBinTo4() {
            val rem = binStream.size() % 4
            if (rem != 0) {
                repeat(4 - rem) { binStream.write(0) }
            }
        }

        fun appendBytesAsBufferView(bytes: ByteArray, target: Int? = null): Int {
            padBinTo4()
            val offset = binStream.size()
            binStream.write(bytes)
            val bvIndex = bufferViews.length()
            val bv = JSONObject()
                .put("buffer", 0)
                .put("byteOffset", offset)
                .put("byteLength", bytes.size)
            if (target != null) {
                bv.put("target", target)
            }
            bufferViews.put(bv)
            return bvIndex
        }

        fun appendFloatArrayAsBufferView(floats: FloatArray, target: Int): Int {
            val bb = ByteBuffer.allocate(floats.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (f in floats) bb.putFloat(f)
            return appendBytesAsBufferView(bb.array(), target)
        }

        fun appendShortArrayAsBufferView(shorts: ShortArray, target: Int): Int {
            val bb = ByteBuffer.allocate(shorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in shorts) bb.putShort(s)
            return appendBytesAsBufferView(bb.array(), target)
        }

        // BufferView 0: Embedded 2x2 opaque white PNG for dynamic garment baseColorMap slot
        val pngBufferViewIdx = appendBytesAsBufferView(placeholderWhitePngBytes, target = null)

        parts.forEachIndexed { index, part ->
            val mesh = part.mesh
            val posBv = appendFloatArrayAsBufferView(mesh.positions, target = 34962) // ARRAY_BUFFER
            val normBv = appendFloatArrayAsBufferView(mesh.normals, target = 34962)
            val uvBv = appendFloatArrayAsBufferView(mesh.uvs, target = 34962)
            val idxBv = appendShortArrayAsBufferView(mesh.indices, target = 34963) // ELEMENT_ARRAY_BUFFER

            // Compute exact POSITION min/max bounds (required by glTF 2.0 specification)
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            if (mesh.positions.isEmpty()) {
                minX = 0f; minY = 0f; minZ = 0f
                maxX = 0f; maxY = 0f; maxZ = 0f
            } else {
                var i = 0
                while (i + 2 < mesh.positions.size) {
                    val x = mesh.positions[i]
                    val y = mesh.positions[i + 1]
                    val z = mesh.positions[i + 2]
                    minX = min(minX, x); maxX = max(maxX, x)
                    minY = min(minY, y); maxY = max(maxY, y)
                    minZ = min(minZ, z); maxZ = max(maxZ, z)
                    i += 3
                }
            }

            val posAccIdx = accessors.length()
            accessors.put(
                JSONObject()
                    .put("bufferView", posBv)
                    .put("componentType", 5126) // FLOAT
                    .put("count", mesh.vertexCount)
                    .put("type", "VEC3")
                    .put("min", JSONArray().put(minX.toDouble()).put(minY.toDouble()).put(minZ.toDouble()))
                    .put("max", JSONArray().put(maxX.toDouble()).put(maxY.toDouble()).put(maxZ.toDouble()))
            )

            val normAccIdx = accessors.length()
            accessors.put(
                JSONObject()
                    .put("bufferView", normBv)
                    .put("componentType", 5126) // FLOAT
                    .put("count", mesh.vertexCount)
                    .put("type", "VEC3")
            )

            val uvAccIdx = accessors.length()
            accessors.put(
                JSONObject()
                    .put("bufferView", uvBv)
                    .put("componentType", 5126) // FLOAT
                    .put("count", mesh.vertexCount)
                    .put("type", "VEC2")
            )

            val idxAccIdx = accessors.length()
            accessors.put(
                JSONObject()
                    .put("bufferView", idxBv)
                    .put("componentType", 5123) // UNSIGNED_SHORT
                    .put("count", mesh.indexCount)
                    .put("type", "SCALAR")
            )

            val pbr = JSONObject()
                .put(
                    "baseColorFactor",
                    JSONArray()
                        .put(part.baseColorLinear[0].toDouble())
                        .put(part.baseColorLinear[1].toDouble())
                        .put(part.baseColorLinear[2].toDouble())
                        .put(1.0)
                )
                .put("metallicFactor", part.metallic.toDouble())
                .put("roughnessFactor", part.roughness.toDouble())

            if (part.bindBaseColorTexture) {
                pbr.put("baseColorTexture", JSONObject().put("index", 0))
            }

            val matIdx = materials.length()
            materials.put(
                JSONObject()
                    .put("name", part.materialName)
                    .put("doubleSided", part.doubleSided)
                    .put("pbrMetallicRoughness", pbr)
            )

            val primitive = JSONObject()
                .put(
                    "attributes",
                    JSONObject()
                        .put("POSITION", posAccIdx)
                        .put("NORMAL", normAccIdx)
                        .put("TEXCOORD_0", uvAccIdx)
                )
                .put("indices", idxAccIdx)
                .put("material", matIdx)

            val meshIdx = meshes.length()
            meshes.put(
                JSONObject()
                    .put("name", part.nodeName)
                    .put("primitives", JSONArray().put(primitive))
            )

            nodes.put(
                JSONObject()
                    .put("name", part.nodeName)
                    .put("mesh", meshIdx)
            )
            sceneNodeIndices.put(index)
        }

        padBinTo4()
        val binBytes = binStream.toByteArray()

        val rootJson = JSONObject()
            .put("asset", JSONObject().put("version", "2.0").put("generator", "VestiaFilament3D"))
            .put("scene", 0)
            .put("scenes", JSONArray().put(JSONObject().put("nodes", sceneNodeIndices)))
            .put("nodes", nodes)
            .put("meshes", meshes)
            .put("materials", materials)
            .put(
                "samplers",
                JSONArray().put(
                    JSONObject()
                        .put("magFilter", 9729) // LINEAR
                        .put("minFilter", 9987) // LINEAR_MIPMAP_LINEAR
                        .put("wrapS", 10497)    // REPEAT
                        .put("wrapT", 10497)    // REPEAT
                )
            )
            .put(
                "images",
                JSONArray().put(
                    JSONObject()
                        .put("bufferView", pngBufferViewIdx)
                        .put("mimeType", "image/png")
                )
            )
            .put(
                "textures",
                JSONArray().put(
                    JSONObject()
                        .put("sampler", 0)
                        .put("source", 0)
                )
            )
            .put("accessors", accessors)
            .put("bufferViews", bufferViews)
            .put("buffers", JSONArray().put(JSONObject().put("byteLength", binBytes.size)))

        val rawJsonBytes = rootJson.toString().toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (rawJsonBytes.size % 4)) % 4
        val jsonChunkLen = rawJsonBytes.size + jsonPad
        val binChunkLen = binBytes.size // already 4-byte aligned

        val totalLength = 12 + 8 + jsonChunkLen + 8 + binChunkLen
        val glb = ByteBuffer.allocateDirect(totalLength).order(ByteOrder.LITTLE_ENDIAN)

        // GLB Header
        glb.putInt(0x46546C67) // "glTF"
        glb.putInt(2)          // version 2
        glb.putInt(totalLength)

        // Chunk 0: JSON
        glb.putInt(jsonChunkLen)
        glb.putInt(0x4E4F534A) // "JSON"
        glb.put(rawJsonBytes)
        repeat(jsonPad) { glb.put(0x20.toByte()) } // space padding

        // Chunk 1: BIN
        glb.putInt(binChunkLen)
        glb.putInt(0x004E4942) // "BIN\0"
        glb.put(binBytes)

        glb.flip()
        return glb
    }
}
