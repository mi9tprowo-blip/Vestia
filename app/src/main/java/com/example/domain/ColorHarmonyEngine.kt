package com.example.domain

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LabColor(val l: Double, val a: Double, val b: Double)

data class HarmonyEvaluation(
    val score: Int,
    val harmonyType: String,
    val averageDeltaE: Double
)

/**
 * Perceptual color science engine: sRGB -> CIE L*a*b* (D65) and official CIEDE2000 (Delta E 00).
 */
object ColorHarmonyEngine {

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF111111)): Color {
        return try {
            val clean = hex.trim().removePrefix("#")
            if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                return fallback
            }
            val rgb = clean.toLong(16)
            Color((0xFF000000L or rgb).toInt())
        } catch (_: Exception) {
            fallback
        }
    }

    fun hexToLab(hex: String): LabColor {
        val c = parseHexColor(hex)
        return rgbToLab(c.red.toDouble(), c.green.toDouble(), c.blue.toDouble())
    }

    fun rgbToLab(rNorm: Double, gNorm: Double, bNorm: Double): LabColor {
        fun linearize(channel: Double): Double =
            if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

        val r = linearize(rNorm.coerceIn(0.0, 1.0))
        val g = linearize(gNorm.coerceIn(0.0, 1.0))
        val b = linearize(bNorm.coerceIn(0.0, 1.0))

        // sRGB to CIE XYZ (D65)
        val x = (r * 0.4124564 + g * 0.3575761 + b * 0.1804375) / 0.95047
        val y = (r * 0.2126729 + g * 0.7151522 + b * 0.0721750) / 1.00000
        val z = (r * 0.0193339 + g * 0.1191920 + b * 0.9503041) / 1.08883

        fun f(t: Double): Double =
            if (t > 0.008856) t.pow(1.0 / 3.0) else (7.787 * t) + (16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)

        return LabColor(
            l = (116.0 * fy) - 16.0,
            a = 500.0 * (fx - fy),
            b = 200.0 * (fy - fz)
        )
    }

    /**
     * Official CIEDE2000 perceptual color difference (Delta E 00).
     */
    fun ciede2000(lab1: LabColor, lab2: LabColor): Double {
        val avgLp = (lab1.l + lab2.l) / 2.0
        val c1 = sqrt(lab1.a * lab1.a + lab1.b * lab1.b)
        val c2 = sqrt(lab2.a * lab2.a + lab2.b * lab2.b)
        val avgC = (c1 + c2) / 2.0
        val avgC7 = avgC.pow(7.0)
        val g = 0.5 * (1.0 - sqrt(avgC7 / (avgC7 + 25.0.pow(7.0))))

        val a1p = (1.0 + g) * lab1.a
        val a2p = (1.0 + g) * lab2.a
        val c1p = sqrt(a1p * a1p + lab1.b * lab1.b)
        val c2p = sqrt(a2p * a2p + lab2.b * lab2.b)
        val avgCp = (c1p + c2p) / 2.0

        fun hueAngle(bVal: Double, aPrime: Double): Double {
            if (bVal == 0.0 && aPrime == 0.0) return 0.0
            val deg = atan2(bVal, aPrime) * 180.0 / PI
            return if (deg >= 0.0) deg else deg + 360.0
        }

        val h1p = hueAngle(lab1.b, a1p)
        val h2p = hueAngle(lab2.b, a2p)

        val dLp = lab2.l - lab1.l
        val dCp = c2p - c1p
        val dhp = when {
            c1p * c2p == 0.0 -> 0.0
            abs(h2p - h1p) <= 180.0 -> h2p - h1p
            h2p - h1p > 180.0 -> h2p - h1p - 360.0
            else -> h2p - h1p + 360.0
        }
        val dHp = 2.0 * sqrt(c1p * c2p) * sin((dhp / 2.0) * PI / 180.0)

        val avgHp = when {
            c1p * c2p == 0.0 -> h1p + h2p
            abs(h1p - h2p) <= 180.0 -> (h1p + h2p) / 2.0
            h1p + h2p < 360.0 -> (h1p + h2p + 360.0) / 2.0
            else -> (h1p + h2p - 360.0) / 2.0
        }

        val t = 1.0 -
            0.17 * cos((avgHp - 30.0) * PI / 180.0) +
            0.24 * cos((2.0 * avgHp) * PI / 180.0) +
            0.32 * cos((3.0 * avgHp + 6.0) * PI / 180.0) -
            0.20 * cos((4.0 * avgHp - 63.0) * PI / 180.0)

        val dTheta = 30.0 * exp(-((avgHp - 275.0) / 25.0).pow(2.0))
        val avgCp7 = avgCp.pow(7.0)
        val rc = 2.0 * sqrt(avgCp7 / (avgCp7 + 25.0.pow(7.0)))
        val sl = 1.0 + (0.015 * (avgLp - 50.0).pow(2.0)) / sqrt(20.0 + (avgLp - 50.0).pow(2.0))
        val sc = 1.0 + 0.045 * avgCp
        val sh = 1.0 + 0.015 * avgCp * t
        val rt = -sin((2.0 * dTheta) * PI / 180.0) * rc

        val termL = dLp / sl
        val termC = dCp / sc
        val termH = dHp / sh

        return sqrt((termL * termL + termC * termC + termH * termH + rt * termC * termH).coerceAtLeast(0.0))
    }

    fun isNeutral(lab: LabColor): Boolean {
        val chroma = sqrt(lab.a * lab.a + lab.b * lab.b)
        return chroma < 14.0
    }

    fun evaluateOutfitHarmony(hexes: List<String>): HarmonyEvaluation {
        if (hexes.isEmpty()) return HarmonyEvaluation(0, "Nessun Capo", 0.0)
        if (hexes.size == 1) return HarmonyEvaluation(90, "Monocromatico Essenziale", 0.0)

        val labs = hexes.map { hexToLab(it) }
        var totalDelta = 0.0
        var pairs = 0
        var neutralPairs = 0

        for (i in labs.indices) {
            for (j in i + 1 until labs.size) {
                val dE = ciede2000(labs[i], labs[j])
                totalDelta += dE
                pairs++
                if (isNeutral(labs[i]) || isNeutral(labs[j])) {
                    neutralPairs++
                }
            }
        }

        val avgDelta = if (pairs > 0) totalDelta / pairs else 0.0
        val neutralRatio = if (pairs > 0) neutralPairs.toDouble() / pairs else 0.0

        return when {
            avgDelta <= 16.0 -> HarmonyEvaluation(96, "Monocromatico Sartoriale", avgDelta)
            neutralRatio >= 0.65 -> HarmonyEvaluation(94, "Neutro Architettonico", avgDelta)
            avgDelta in 16.0..34.0 -> HarmonyEvaluation(91, "Armonia Analoga", avgDelta)
            avgDelta in 34.0..55.0 -> HarmonyEvaluation(86, "Contrasto Equilibrato", avgDelta)
            else -> HarmonyEvaluation(76, "Contrasto Editoriale", avgDelta)
        }
    }
}
