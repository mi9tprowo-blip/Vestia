package com.example.ui.mannequin3d

import com.example.model.Garment
import com.example.model.MannequinModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Separate-stream 3D mesh buffers ready for direct glTF 2.0 / Filament binary packing.
 */
class Mesh3D(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: ShortArray
) {
    val vertexCount: Int get() = positions.size / 3
    val indexCount: Int get() = indices.size
}

private data class CrossSectionRing(
    val y: Float,
    val rx: Float,
    val rz: Float,
    val cx: Float = 0f,
    val cz: Float = 0f,
    val v: Float = 0f
)

private class MeshAccumulator {
    private val positions = ArrayList<Float>(1024)
    private val normals = ArrayList<Float>(1024)
    private val uvs = ArrayList<Float>(512)
    private val indices = ArrayList<Short>(2048)
    private var vertexCount = 0

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float
    ): Short {
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        positions.add(x)
        positions.add(y)
        positions.add(z)
        normals.add(nx / len)
        normals.add(ny / len)
        normals.add(nz / len)
        uvs.add(u)
        uvs.add(v)
        check(vertexCount <= 65_535) { "Mesh exceeded 16-bit glTF index limit ($vertexCount vertices)" }
        val idx = vertexCount.toShort()
        vertexCount++
        return idx
    }

    fun addTriangle(a: Short, b: Short, c: Short) {
        indices.add(a)
        indices.add(b)
        indices.add(c)
    }

    fun addQuad(a: Short, b: Short, c: Short, d: Short) {
        indices.add(a)
        indices.add(b)
        indices.add(c)
        indices.add(a)
        indices.add(c)
        indices.add(d)
    }

    /**
     * Generates a smooth lofted 3D surface from anatomical cross-section rings.
     * Supports both closed tubes (torso, limbs, trousers) and open-front garments
     * (open tailored coat with real 3D interior visibility and folded lapels).
     *
     * Angle 0 = +Z (front center of mannequin), PI/2 = +X (left), PI = -Z (back), -PI/2 = -X (right).
     */
    fun addLoftedSurface(
        rings: List<CrossSectionRing>,
        radialSegments: Int = 36,
        openFrontHalfAngles: List<Float>? = null,
        doubleSided: Boolean = false,
        capTop: Boolean = false,
        capBottom: Boolean = false,
        uScale: Float = 1f
    ) {
        if (rings.size < 2) return
        val isOpen = openFrontHalfAngles != null
        val ringStartIndices = IntArray(rings.size)
        val stride = radialSegments + 1

        for (r in rings.indices) {
            ringStartIndices[r] = vertexCount
            val ring = rings[r]
            val prevRing = rings[(r - 1).coerceAtLeast(0)]
            val nextRing = rings[(r + 1).coerceAtMost(rings.lastIndex)]
            val dy = (nextRing.y - prevRing.y).coerceAtLeast(1e-4f)
            val drx = nextRing.rx - prevRing.rx
            val drz = nextRing.rz - prevRing.rz
            val openGap = openFrontHalfAngles?.get(r) ?: 0f

            for (s in 0..radialSegments) {
                val t = s.toFloat() / radialSegments.toFloat()
                val angle = if (isOpen) {
                    // Sweep from +openGap around +X -> -Z (back) -> -X -> (2*PI - openGap)
                    openGap + t * (2f * PI.toFloat() - 2f * openGap)
                } else {
                    t * 2f * PI.toFloat()
                }
                val sinA = sin(angle)
                val cosA = cos(angle)

                val x = ring.cx + ring.rx * sinA
                val z = ring.cz + ring.rz * cosA

                // Outward ellipse normal adjusted for vertical slope
                val slopeSlope = (drx * sinA * sinA + drz * cosA * cosA) / dy
                val nx = sinA / ring.rx.coerceAtLeast(0.01f)
                val nz = cosA / ring.rz.coerceAtLeast(0.01f)
                val ny = -slopeSlope * 0.65f

                // Continuous UV wrap so textures tile smoothly 360° with zero seam or back stretch
                val u = if (isOpen) {
                    t * uScale
                } else {
                    (t + 0.5f) * uScale
                }
                addVertex(x, ring.y, z, nx, ny, nz, u, ring.v)
            }
        }

        // Connect adjacent rings (Filament doubleSided handles backface normals natively)
        for (r in 0 until rings.lastIndex) {
            val row0 = ringStartIndices[r]
            val row1 = ringStartIndices[r + 1]
            for (s in 0 until radialSegments) {
                val a = (row0 + s).toShort()
                val b = (row0 + s + 1).toShort()
                val c = (row1 + s + 1).toShort()
                val d = (row1 + s).toShort()
                addQuad(a, b, c, d)
            }
        }

        if (capTop && !isOpen) {
            val top = rings.last()
            val center = addVertex(top.cx, top.y, top.cz, 0f, 1f, 0f, 0.5f, top.v)
            val row = ringStartIndices.last()
            for (s in 0 until radialSegments) {
                addTriangle(center, (row + s).toShort(), (row + s + 1).toShort())
            }
        }

        if (capBottom && !isOpen) {
            val bottom = rings.first()
            val center = addVertex(bottom.cx, bottom.y, bottom.cz, 0f, -1f, 0f, 0.5f, bottom.v)
            val row = ringStartIndices.first()
            for (s in 0 until radialSegments) {
                addTriangle(center, (row + s + 1).toShort(), (row + s).toShort())
            }
        }
    }

    /**
     * Smooth 3D ellipsoid for head, shoulder caps, joints, and sculpted shoe forms.
     */
    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 16,
        slices: Int = 24
    ) {
        val base = vertexCount
        for (i in 0..stacks) {
            val phi = (-PI / 2.0 + PI * i / stacks).toFloat()
            val cosPhi = cos(phi)
            val sinPhi = sin(phi)
            val v = 1f - i.toFloat() / stacks.toFloat()

            for (j in 0..slices) {
                val theta = (2.0 * PI * j / slices).toFloat()
                val sinT = sin(theta)
                val cosT = cos(theta)

                val x = cx + rx * cosPhi * sinT
                val y = cy + ry * sinPhi
                val z = cz + rz * cosPhi * cosT
                val nx = cosPhi * sinT / rx.coerceAtLeast(0.01f)
                val ny = sinPhi / ry.coerceAtLeast(0.01f)
                val nz = cosPhi * cosT / rz.coerceAtLeast(0.01f)
                val u = j.toFloat() / slices.toFloat()
                addVertex(x, y, z, nx, ny, nz, u, v)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (base + i * stride + j).toShort()
                val b = (base + i * stride + j + 1).toShort()
                val c = (base + (i + 1) * stride + j + 1).toShort()
                val d = (base + (i + 1) * stride + j).toShort()
                addQuad(a, b, c, d)
            }
        }
    }

    /**
     * Adds sculpted 3D notched lapels along the open front edges of a coat/blazer
     * so the layering over a T-shirt/shirt looks unmistakably tailored in 3D.
     */
    fun addCoatLapel(
        side: Float, // -1f right, +1f left
        rings: List<CrossSectionRing>,
        openAngles: List<Float>,
        lapelWidth: Float
    ) {
        if (rings.size < 3) return
        // Lapel spans from upper chest to collar (top ~45% of coat)
        val startIdx = (rings.size * 0.50f).toInt().coerceIn(0, rings.lastIndex - 1)
        val startVert = vertexCount
        val count = rings.size - startIdx

        for (i in startIdx until rings.size) {
            val ring = rings[i]
            val progress = (i - startIdx).toFloat() / (count - 1).coerceAtLeast(1).toFloat()
            val openAngle = openAngles[i]
            val edgeAngle = if (side > 0f) openAngle else (2f * PI.toFloat() - openAngle)
            val sinE = sin(edgeAngle)
            val cosE = cos(edgeAngle)

            // Inner fold right on the open front seam
            val inX = ring.cx + (ring.rx + 0.004f) * sinE
            val inZ = ring.cz + (ring.rz + 0.006f) * cosE

            // Outer lapel peak flares outward at mid-chest and tapers neatly to collar & waist
            val flare = sin(progress * PI.toFloat()).coerceAtLeast(0.18f) * lapelWidth
            val outAngle = edgeAngle + side * (flare * 3.8f)
            val outX = ring.cx + (ring.rx + 0.011f) * sin(outAngle)
            val outZ = ring.cz + (ring.rz + 0.014f) * cos(outAngle)

            addVertex(inX, ring.y, inZ, side * 0.25f, 0.1f, 0.95f, 0.45f, ring.v)
            addVertex(outX, ring.y, outZ, side * 0.45f, 0.12f, 0.88f, 0.55f, ring.v)
        }

        for (i in 0 until count - 1) {
            val a = (startVert + i * 2).toShort()
            val b = (startVert + i * 2 + 1).toShort()
            val c = (startVert + (i + 1) * 2 + 1).toShort()
            val d = (startVert + (i + 1) * 2).toShort()
            addQuad(a, b, c, d)
        }
    }

    fun build(): Mesh3D {
        return Mesh3D(
            positions = positions.toFloatArray(),
            normals = normals.toFloatArray(),
            uvs = uvs.toFloatArray(),
            indices = indices.toShortArray()
        )
    }
}

/**
 * Procedural high-resolution 3D anatomical mannequin & layered couture garment generator.
 * Coordinates are in meters-like normalized height: feet at y = -0.92, head crown at y = +0.92.
 */
object MannequinMeshBuilder {

    private data class Proportions(
        val shoulderHalf: Float,
        val chestRx: Float,
        val chestRz: Float,
        val waistRx: Float,
        val waistRz: Float,
        val hipRx: Float,
        val hipRz: Float,
        val neckR: Float,
        val armRadiusTop: Float,
        val armRadiusWrist: Float,
        val thighR: Float,
        val calfR: Float,
        val ankleR: Float,
        val legSpreadX: Float
    )

    private fun proportionsFor(model: MannequinModel): Proportions = when (model) {
        MannequinModel.HOMME -> Proportions(
            shoulderHalf = 0.255f,
            chestRx = 0.210f,
            chestRz = 0.132f,
            waistRx = 0.168f,
            waistRz = 0.116f,
            hipRx = 0.184f,
            hipRz = 0.122f,
            neckR = 0.062f,
            armRadiusTop = 0.056f,
            armRadiusWrist = 0.033f,
            thighR = 0.088f,
            calfR = 0.058f,
            ankleR = 0.040f,
            legSpreadX = 0.098f
        )
        MannequinModel.FEMME -> Proportions(
            shoulderHalf = 0.212f,
            chestRx = 0.175f,
            chestRz = 0.128f,
            waistRx = 0.128f,
            waistRz = 0.096f,
            hipRx = 0.194f,
            hipRz = 0.126f,
            neckR = 0.050f,
            armRadiusTop = 0.046f,
            armRadiusWrist = 0.027f,
            thighR = 0.085f,
            calfR = 0.052f,
            ankleR = 0.035f,
            legSpreadX = 0.090f
        )
    }

    /**
     * Studio circular pedestal beneath the mannequin's feet.
     */
    fun buildPedestal(): Mesh3D {
        val acc = MeshAccumulator()
        val rings = listOf(
            CrossSectionRing(y = -0.975f, rx = 0.36f, rz = 0.36f, v = 0f),
            CrossSectionRing(y = -0.935f, rx = 0.35f, rz = 0.35f, v = 0.5f),
            CrossSectionRing(y = -0.922f, rx = 0.32f, rz = 0.32f, v = 1f)
        )
        acc.addLoftedSurface(rings, radialSegments = 48, capTop = true, capBottom = true)
        return acc.build()
    }

    /**
     * Full sculpted 3D couture mannequin body (head, neck, torso, relaxed arms, legs, feet).
     */
    fun buildMannequinBody(model: MannequinModel): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()

        // 1. Sculpted Head & Jawline
        acc.addEllipsoid(
            cx = 0f, cy = 0.775f, cz = 0.012f,
            rx = if (model == MannequinModel.HOMME) 0.094f else 0.086f,
            ry = 0.118f,
            rz = 0.104f,
            stacks = 18,
            slices = 28
        )

        // 2. Neck + Contoured Torso + Pelvis (continuous loft for seamless editorial elegance)
        val torsoRings = listOf(
            CrossSectionRing(y = -0.055f, rx = p.hipRx * 0.86f, rz = p.hipRz * 0.82f, cz = -0.005f, v = 1.00f),
            CrossSectionRing(y = 0.015f, rx = p.hipRx, rz = p.hipRz, cz = -0.004f, v = 0.88f),
            CrossSectionRing(y = 0.095f, rx = p.hipRx * 0.88f, rz = p.hipRz * 0.88f, cz = 0.000f, v = 0.76f),
            CrossSectionRing(y = 0.185f, rx = p.waistRx, rz = p.waistRz, cz = 0.006f, v = 0.62f),
            CrossSectionRing(y = 0.295f, rx = p.chestRx * 0.94f, rz = p.chestRz * 0.95f, cz = 0.014f, v = 0.45f),
            CrossSectionRing(y = 0.405f, rx = p.chestRx, rz = p.chestRz, cz = 0.018f, v = 0.30f),
            CrossSectionRing(y = 0.505f, rx = p.shoulderHalf * 0.96f, rz = p.chestRz * 0.84f, cz = 0.004f, v = 0.18f),
            CrossSectionRing(y = 0.565f, rx = p.shoulderHalf * 0.52f, rz = p.neckR * 1.32f, cz = 0.000f, v = 0.10f),
            CrossSectionRing(y = 0.605f, rx = p.neckR * 1.06f, rz = p.neckR * 1.06f, cz = 0.004f, v = 0.05f),
            CrossSectionRing(y = 0.680f, rx = p.neckR * 0.96f, rz = p.neckR * 0.96f, cz = 0.008f, v = 0.00f)
        )
        acc.addLoftedSurface(torsoRings, radialSegments = 40, capTop = true, capBottom = true)

        // 3. Relaxed Sculpted Arms (left & right)
        listOf(-1f, 1f).forEach { dir ->
            val shX = dir * (p.shoulderHalf - 0.012f)
            acc.addEllipsoid(shX, 0.500f, 0.000f, p.armRadiusTop * 1.15f, p.armRadiusTop * 1.15f, p.armRadiusTop * 1.10f, 10, 14)

            val armRings = listOf(
                CrossSectionRing(y = -0.020f, rx = p.armRadiusWrist * 0.82f, rz = p.armRadiusWrist * 1.08f, cx = dir * (p.hipRx + 0.095f), cz = 0.025f, v = 1.0f),
                CrossSectionRing(y = 0.055f, rx = p.armRadiusWrist, rz = p.armRadiusWrist * 0.96f, cx = dir * (p.hipRx + 0.092f), cz = 0.016f, v = 0.86f),
                CrossSectionRing(y = 0.195f, rx = p.armRadiusTop * 0.78f, rz = p.armRadiusTop * 0.78f, cx = dir * (p.shoulderHalf + 0.050f), cz = -0.008f, v = 0.56f),
                CrossSectionRing(y = 0.355f, rx = p.armRadiusTop * 0.90f, rz = p.armRadiusTop * 0.90f, cx = dir * (p.shoulderHalf + 0.036f), cz = -0.004f, v = 0.28f),
                CrossSectionRing(y = 0.502f, rx = p.armRadiusTop, rz = p.armRadiusTop, cx = shX, cz = 0.000f, v = 0.0f)
            )
            acc.addLoftedSurface(armRings, radialSegments = 20, capTop = true, capBottom = true)
            // Sculpted hand oval
            acc.addEllipsoid(
                cx = dir * (p.hipRx + 0.095f),
                cy = -0.055f,
                cz = 0.030f,
                rx = p.armRadiusWrist * 0.85f,
                ry = 0.052f,
                rz = p.armRadiusWrist * 1.15f,
                stacks = 8,
                slices = 12
            )
        }

        // 4. Sculpted Legs & Feet (natural fashion stance)
        listOf(-1f, 1f).forEach { dir ->
            val legRings = listOf(
                CrossSectionRing(y = -0.875f, rx = p.ankleR, rz = p.ankleR * 1.06f, cx = dir * (p.legSpreadX * 1.04f), cz = -0.008f, v = 1.0f),
                CrossSectionRing(y = -0.660f, rx = p.calfR, rz = p.calfR * 1.06f, cx = dir * (p.legSpreadX * 1.00f), cz = -0.014f, v = 0.75f),
                CrossSectionRing(y = -0.455f, rx = p.calfR * 1.06f, rz = p.calfR * 1.04f, cx = dir * (p.legSpreadX * 0.98f), cz = 0.004f, v = 0.50f),
                CrossSectionRing(y = -0.220f, rx = p.thighR * 0.92f, rz = p.thighR * 0.94f, cx = dir * (p.legSpreadX * 1.00f), cz = 0.004f, v = 0.22f),
                CrossSectionRing(y = -0.030f, rx = p.thighR, rz = p.thighR * 1.02f, cx = dir * (p.legSpreadX * 0.98f), cz = -0.002f, v = 0.0f)
            )
            acc.addLoftedSurface(legRings, radialSegments = 24, capTop = true, capBottom = true)

            // Sculpted foot
            acc.addEllipsoid(
                cx = dir * (p.legSpreadX * 1.06f),
                cy = -0.896f,
                cz = 0.044f,
                rx = p.ankleR * 1.12f,
                ry = 0.028f,
                rz = 0.095f,
                stacks = 10,
                slices = 16
            )
        }

        return acc.build()
    }

    /**
     * 3D TOP Mesh (T-shirt, Shirt, Knitwear, or Turtleneck).
     * Physically offset outward (+0.015) from mannequin torso so it fits cleanly with zero z-fighting,
     * and stays strictly INSIDE the Outerwear/Coat mesh.
     */
    fun buildTopMesh(model: MannequinModel, garment: Garment): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()
        val pad = 0.015f

        val isTurtleneck = garment.name.contains("dolcevita", ignoreCase = true) ||
            garment.subcategory.contains("dolcevita", ignoreCase = true)
        val isShortSleeve = garment.name.contains("t-shirt", ignoreCase = true) ||
            garment.name.contains("maglietta", ignoreCase = true) ||
            garment.name.contains("polo", ignoreCase = true) ||
            garment.subcategory.contains("maglietta", ignoreCase = true) ||
            garment.thermalWeight <= 2

        val bodyRings = mutableListOf(
            CrossSectionRing(y = 0.070f, rx = p.hipRx * 0.92f + pad, rz = p.hipRz * 0.90f + pad, cz = 0.000f, v = 1.00f),
            CrossSectionRing(y = 0.185f, rx = p.waistRx + pad * 1.15f, rz = p.waistRz + pad * 1.15f, cz = 0.006f, v = 0.78f),
            CrossSectionRing(y = 0.295f, rx = p.chestRx * 0.96f + pad, rz = p.chestRz * 0.96f + pad, cz = 0.014f, v = 0.56f),
            CrossSectionRing(y = 0.405f, rx = p.chestRx + pad, rz = p.chestRz + pad, cz = 0.018f, v = 0.34f),
            CrossSectionRing(y = 0.505f, rx = p.shoulderHalf * 0.97f + pad, rz = p.chestRz * 0.86f + pad, cz = 0.004f, v = 0.14f),
            CrossSectionRing(y = 0.560f, rx = p.shoulderHalf * 0.54f + pad * 0.8f, rz = p.neckR * 1.38f + pad * 0.7f, cz = 0.002f, v = 0.04f)
        )
        if (isTurtleneck) {
            bodyRings.add(CrossSectionRing(y = 0.605f, rx = p.neckR + 0.012f, rz = p.neckR + 0.012f, cz = 0.005f, v = 0.02f))
            bodyRings.add(CrossSectionRing(y = 0.650f, rx = p.neckR + 0.011f, rz = p.neckR + 0.011f, cz = 0.006f, v = 0.00f))
        } else {
            // Clean tailored crew-neck collar ring
            bodyRings.add(CrossSectionRing(y = 0.578f, rx = p.neckR * 1.36f, rz = p.neckR * 1.32f, cz = 0.004f, v = 0.00f))
        }

        acc.addLoftedSurface(bodyRings, radialSegments = 40, uScale = 2.0f)

        // 3D Sleeves (short sleeve for t-shirt/polo or full long sleeve for knitwear/shirts)
        val sleevePad = 0.013f
        listOf(-1f, 1f).forEach { dir ->
            val shX = dir * (p.shoulderHalf - 0.008f)
            val sleeveRings = if (isShortSleeve) {
                listOf(
                    CrossSectionRing(y = 0.340f, rx = p.armRadiusTop * 0.96f + sleevePad, rz = p.armRadiusTop * 0.96f + sleevePad, cx = dir * (p.shoulderHalf + 0.038f), cz = -0.004f, v = 0.52f),
                    CrossSectionRing(y = 0.425f, rx = p.armRadiusTop + sleevePad, rz = p.armRadiusTop + sleevePad, cx = dir * (p.shoulderHalf + 0.018f), cz = -0.002f, v = 0.30f),
                    CrossSectionRing(y = 0.506f, rx = p.armRadiusTop * 1.06f + sleevePad, rz = p.armRadiusTop * 1.02f + sleevePad, cx = shX, cz = 0.000f, v = 0.14f)
                )
            } else {
                listOf(
                    CrossSectionRing(y = 0.070f, rx = p.armRadiusWrist + sleevePad * 0.9f, rz = p.armRadiusWrist + sleevePad * 0.9f, cx = dir * (p.hipRx + 0.090f), cz = 0.015f, v = 0.94f),
                    CrossSectionRing(y = 0.205f, rx = p.armRadiusTop * 0.82f + sleevePad, rz = p.armRadiusTop * 0.82f + sleevePad, cx = dir * (p.shoulderHalf + 0.050f), cz = -0.008f, v = 0.62f),
                    CrossSectionRing(y = 0.355f, rx = p.armRadiusTop * 0.94f + sleevePad, rz = p.armRadiusTop * 0.94f + sleevePad, cx = dir * (p.shoulderHalf + 0.036f), cz = -0.004f, v = 0.36f),
                    CrossSectionRing(y = 0.506f, rx = p.armRadiusTop * 1.06f + sleevePad, rz = p.armRadiusTop * 1.02f + sleevePad, cx = shX, cz = 0.000f, v = 0.14f)
                )
            }
            acc.addLoftedSurface(sleeveRings, radialSegments = 20, doubleSided = true)
            // Smooth shoulder cap connecting sleeve to torso seamlessly
            acc.addEllipsoid(
                cx = shX,
                cy = 0.504f,
                cz = 0.001f,
                rx = p.armRadiusTop + sleevePad * 1.15f,
                ry = p.armRadiusTop * 0.95f + sleevePad,
                rz = p.armRadiusTop + sleevePad,
                stacks = 8,
                slices = 14
            )
        }

        return acc.build()
    }

    /**
     * 3D OUTERWEAR Mesh (Coat / Trench / Blazer / Jacket).
     * Physically sits OUTSIDE the TOP mesh (+0.038 radial clearance) so when worn over a T-shirt,
     * the coat wraps cleanly OVER the shirt. In open-front mode, the front center is genuinely open
     * with 3D notched lapels so you see the 3D T-shirt underneath from every viewing angle!
     */
    fun buildOuterwearMesh(
        model: MannequinModel,
        garment: Garment,
        openFront: Boolean
    ): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()
        val pad = 0.039f

        val isLongCoat = garment.name.contains("cappotto", ignoreCase = true) ||
            garment.name.contains("trench", ignoreCase = true) ||
            garment.subcategory.contains("cappotto", ignoreCase = true) ||
            garment.thermalWeight >= 4

        val coatRings = mutableListOf<CrossSectionRing>()
        val openAngles = mutableListOf<Float>()

        if (isLongCoat) {
            coatRings.add(CrossSectionRing(y = -0.340f, rx = p.hipRx + pad + 0.042f, rz = p.hipRz + pad + 0.034f, cz = -0.002f, v = 1.00f))
            openAngles.add(0.46f)
            coatRings.add(CrossSectionRing(y = -0.150f, rx = p.hipRx + pad + 0.026f, rz = p.hipRz + pad + 0.022f, cz = -0.002f, v = 0.80f))
            openAngles.add(0.42f)
        } else {
            // Tailored blazer / jacket hem just below hip
            coatRings.add(CrossSectionRing(y = -0.085f, rx = p.hipRx + pad + 0.016f, rz = p.hipRz + pad + 0.014f, cz = -0.001f, v = 1.00f))
            openAngles.add(0.42f)
        }

        coatRings.add(CrossSectionRing(y = 0.025f, rx = p.hipRx + pad + 0.008f, rz = p.hipRz + pad + 0.006f, cz = 0.000f, v = 0.66f))
        openAngles.add(0.38f)

        coatRings.add(CrossSectionRing(y = 0.185f, rx = p.waistRx + pad + 0.026f, rz = p.waistRz + pad + 0.016f, cz = 0.006f, v = 0.50f))
        openAngles.add(0.36f)

        coatRings.add(CrossSectionRing(y = 0.305f, rx = p.chestRx + pad + 0.008f, rz = p.chestRz + pad + 0.008f, cz = 0.014f, v = 0.36f))
        openAngles.add(0.38f)

        coatRings.add(CrossSectionRing(y = 0.415f, rx = p.chestRx + pad + 0.010f, rz = p.chestRz + pad + 0.008f, cz = 0.016f, v = 0.24f))
        openAngles.add(0.42f)

        coatRings.add(CrossSectionRing(y = 0.515f, rx = p.shoulderHalf + pad + 0.008f, rz = p.chestRz * 0.90f + pad, cz = 0.004f, v = 0.10f))
        openAngles.add(0.46f)

        // Tailored stand collar framing the neck
        coatRings.add(CrossSectionRing(y = 0.592f, rx = p.neckR * 1.55f + 0.016f, rz = p.neckR * 1.48f + 0.016f, cz = 0.002f, v = 0.00f))
        openAngles.add(0.62f)

        if (openFront) {
            acc.addLoftedSurface(
                rings = coatRings,
                radialSegments = 40,
                openFrontHalfAngles = openAngles,
                uScale = 2.0f
            )
            // Left and right sculpted 3D notched lapels
            acc.addCoatLapel(side = 1f, rings = coatRings, openAngles = openAngles, lapelWidth = 0.068f)
            acc.addCoatLapel(side = -1f, rings = coatRings, openAngles = openAngles, lapelWidth = 0.068f)
        } else {
            // Closed tailored coat with open upper V-collar so the shirt neckline still peeks naturally
            val closedVAngles = openAngles.mapIndexed { idx, baseAngle ->
                if (idx >= coatRings.lastIndex - 1) baseAngle * 0.72f else 0.02f
            }
            acc.addLoftedSurface(
                rings = coatRings,
                radialSegments = 40,
                openFrontHalfAngles = closedVAngles,
                uScale = 2.0f
            )
        }

        // Structured Coat Sleeves (radially wider than Top sleeves so they cleanly envelop them)
        val sleevePad = 0.032f
        listOf(-1f, 1f).forEach { dir ->
            val shX = dir * (p.shoulderHalf + 0.004f)
            val sleeveRings = listOf(
                CrossSectionRing(y = 0.065f, rx = p.armRadiusWrist + sleevePad * 0.92f, rz = p.armRadiusWrist + sleevePad * 0.92f, cx = dir * (p.hipRx + 0.094f), cz = 0.015f, v = 0.92f),
                CrossSectionRing(y = 0.205f, rx = p.armRadiusTop * 0.85f + sleevePad, rz = p.armRadiusTop * 0.85f + sleevePad, cx = dir * (p.shoulderHalf + 0.054f), cz = -0.008f, v = 0.62f),
                CrossSectionRing(y = 0.365f, rx = p.armRadiusTop * 0.96f + sleevePad, rz = p.armRadiusTop * 0.96f + sleevePad, cx = dir * (p.shoulderHalf + 0.040f), cz = -0.004f, v = 0.34f),
                CrossSectionRing(y = 0.515f, rx = p.armRadiusTop * 1.08f + sleevePad, rz = p.armRadiusTop * 1.04f + sleevePad, cx = shX, cz = 0.000f, v = 0.10f)
            )
            acc.addLoftedSurface(sleeveRings, radialSegments = 22, doubleSided = true)
            acc.addEllipsoid(
                cx = shX,
                cy = 0.515f,
                cz = 0.001f,
                rx = p.armRadiusTop + sleevePad * 1.08f,
                ry = p.armRadiusTop * 0.92f + sleevePad * 0.95f,
                rz = p.armRadiusTop + sleevePad * 0.98f,
                stacks = 8,
                slices = 14
            )
        }

        return acc.build()
    }

    /**
     * 3D BOTTOM Mesh (Tailored Trousers or Midi Skirt).
     */
    fun buildBottomMesh(model: MannequinModel, garment: Garment): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()
        val pad = 0.016f

        val isSkirt = garment.name.contains("gonna", ignoreCase = true) ||
            garment.subcategory.contains("gonna", ignoreCase = true) ||
            garment.name.contains("skirt", ignoreCase = true)

        if (isSkirt) {
            val skirtRings = listOf(
                CrossSectionRing(y = -0.520f, rx = p.hipRx + 0.075f, rz = p.hipRz + 0.068f, cz = 0.000f, v = 1.00f),
                CrossSectionRing(y = -0.260f, rx = p.hipRx + 0.044f, rz = p.hipRz + 0.038f, cz = 0.000f, v = 0.65f),
                CrossSectionRing(y = 0.015f, rx = p.hipRx + pad, rz = p.hipRz + pad, cz = -0.002f, v = 0.30f),
                CrossSectionRing(y = 0.165f, rx = p.waistRx + pad * 0.95f, rz = p.waistRz + pad * 0.95f, cz = 0.006f, v = 0.00f)
            )
            acc.addLoftedSurface(skirtRings, radialSegments = 40, doubleSided = true)
        } else {
            // Tailored Waist & Pelvis block
            val pelvisRings = listOf(
                CrossSectionRing(y = -0.060f, rx = p.hipRx * 0.94f + pad, rz = p.hipRz * 0.92f + pad, cz = -0.004f, v = 0.28f),
                CrossSectionRing(y = 0.025f, rx = p.hipRx + pad, rz = p.hipRz + pad, cz = -0.002f, v = 0.18f),
                CrossSectionRing(y = 0.115f, rx = p.hipRx * 0.88f + pad, rz = p.hipRz * 0.88f + pad, cz = 0.002f, v = 0.08f),
                CrossSectionRing(y = 0.172f, rx = p.waistRx + pad * 0.95f, rz = p.waistRz + pad * 0.95f, cz = 0.006f, v = 0.00f)
            )
            acc.addLoftedSurface(pelvisRings, radialSegments = 36, capBottom = true)

            // Two tailored trouser legs with natural drape
            val legPad = 0.017f
            listOf(-1f, 1f).forEach { dir ->
                val trouserLegRings = listOf(
                    CrossSectionRing(y = -0.840f, rx = p.ankleR + legPad * 1.45f, rz = p.ankleR + legPad * 1.45f, cx = dir * (p.legSpreadX * 1.04f), cz = -0.006f, v = 1.00f),
                    CrossSectionRing(y = -0.640f, rx = p.calfR + legPad * 1.25f, rz = p.calfR + legPad * 1.25f, cx = dir * (p.legSpreadX * 1.00f), cz = -0.010f, v = 0.78f),
                    CrossSectionRing(y = -0.440f, rx = p.calfR * 1.12f + legPad * 1.2f, rz = p.calfR * 1.12f + legPad * 1.2f, cx = dir * (p.legSpreadX * 0.98f), cz = 0.004f, v = 0.56f),
                    CrossSectionRing(y = -0.220f, rx = p.thighR * 0.96f + legPad, rz = p.thighR * 0.98f + legPad, cx = dir * (p.legSpreadX * 1.00f), cz = 0.004f, v = 0.36f),
                    CrossSectionRing(y = -0.030f, rx = p.thighR + legPad, rz = p.thighR * 1.02f + legPad, cx = dir * (p.legSpreadX * 0.98f), cz = -0.002f, v = 0.22f)
                )
                acc.addLoftedSurface(trouserLegRings, radialSegments = 24, doubleSided = true)
            }
        }
        return acc.build()
    }

    /**
     * 3D SHOES Mesh (Tailored Loafers / Sneakers / Boots).
     */
    fun buildShoesMesh(model: MannequinModel): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()
        listOf(-1f, 1f).forEach { dir ->
            val fx = dir * (p.legSpreadX * 1.06f)
            // Main shoe vamp & toe box
            acc.addEllipsoid(
                cx = fx,
                cy = -0.892f,
                cz = 0.052f,
                rx = p.ankleR * 1.38f,
                ry = 0.036f,
                rz = 0.116f,
                stacks = 12,
                slices = 18
            )
            // Ankle collar cuff
            val cuffRings = listOf(
                CrossSectionRing(y = -0.905f, rx = p.ankleR * 1.32f, rz = p.ankleR * 1.38f, cx = fx, cz = -0.006f, v = 1f),
                CrossSectionRing(y = -0.840f, rx = p.ankleR * 1.24f, rz = p.ankleR * 1.26f, cx = fx, cz = -0.008f, v = 0f)
            )
            acc.addLoftedSurface(cuffRings, radialSegments = 18, capBottom = true)
        }
        return acc.build()
    }

    /**
     * 3D ACCESSORIES Mesh (Tailored Waist Belt or Draped Neck Scarf).
     */
    fun buildAccessoryMesh(model: MannequinModel, garment: Garment): Mesh3D {
        val p = proportionsFor(model)
        val acc = MeshAccumulator()
        val isScarf = garment.name.contains("sciarpa", ignoreCase = true) ||
            garment.name.contains("foulard", ignoreCase = true) ||
            garment.subcategory.contains("sciarpa", ignoreCase = true)

        if (isScarf) {
            val scarfRings = listOf(
                CrossSectionRing(y = 0.555f, rx = p.neckR * 1.95f, rz = p.neckR * 1.85f, cz = 0.012f, v = 1f),
                CrossSectionRing(y = 0.605f, rx = p.neckR * 1.65f, rz = p.neckR * 1.60f, cz = 0.010f, v = 0.5f),
                CrossSectionRing(y = 0.650f, rx = p.neckR * 1.48f, rz = p.neckR * 1.44f, cz = 0.008f, v = 0f)
            )
            acc.addLoftedSurface(scarfRings, radialSegments = 28, doubleSided = true)
        } else {
            // Tailored waist belt sitting crisply around waist
            val beltPad = 0.023f
            val beltRings = listOf(
                CrossSectionRing(y = 0.145f, rx = p.waistRx + beltPad, rz = p.waistRz + beltPad, cz = 0.006f, v = 1f),
                CrossSectionRing(y = 0.190f, rx = p.waistRx + beltPad, rz = p.waistRz + beltPad, cz = 0.006f, v = 0f)
            )
            acc.addLoftedSurface(beltRings, radialSegments = 36, doubleSided = true)
        }
        return acc.build()
    }
}
