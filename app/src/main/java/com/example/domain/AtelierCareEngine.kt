package com.example.domain

import com.example.model.DailyLookRecommendation
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.WeatherSnapshot
import kotlin.math.abs

/**
 * Sartorial domain engine: Atelier Care noble fiber rest cycles (24h / 48h),
 * dress-code formality matrix (1-10), and weather-aware Daily Look curation.
 */
object AtelierCareEngine {

    private val heavyNobleFibers48h = listOf(
        "cashmere", "cachemire", "lana vergine", "vigogna", "vicuna",
        "alpaca", "mohair", "super 100", "super 120", "super 150", "tweed"
    )

    private val delicateFibers24h = listOf(
        "seta", "silk", "lino", "linen", "merino", "lana merino", "raso"
    )

    fun requiredRestHours(fabric: String): Int {
        val normalized = fabric.lowercase()
        return when {
            heavyNobleFibers48h.any { normalized.contains(it) } -> 48
            delicateFibers24h.any { normalized.contains(it) } -> 24
            else -> 0
        }
    }

    fun restHoursRemaining(garment: Garment, nowMillis: Long = System.currentTimeMillis()): Int {
        val requiredHours = requiredRestHours(garment.fabric)
        if (requiredHours == 0) return 0
        val lastWornMillis = garment.lastWornAt?.toDate()?.time ?: return 0
        val elapsedMillis = (nowMillis - lastWornMillis).coerceAtLeast(0L)
        val requiredMillis = requiredHours * 3_600_000L
        val remainingMillis = requiredMillis - elapsedMillis
        if (remainingMillis <= 0L) return 0
        return ((remainingMillis + 3_599_999L) / 3_600_000L).toInt()
    }

    fun isResting(garment: Garment, nowMillis: Long = System.currentTimeMillis()): Boolean =
        restHoursRemaining(garment, nowMillis) > 0

    fun restEndsAtMillis(garment: Garment, wornAtMillis: Long = System.currentTimeMillis()): Long? {
        val requiredHours = requiredRestHours(garment.fabric)
        if (requiredHours <= 0) return null
        return wornAtMillis + requiredHours * 3_600_000L
    }

    fun isFormalityCompatible(garments: List<Garment>): Boolean {
        if (garments.size <= 1) return true
        val minFormality = garments.minOf { it.formality }
        val maxFormality = garments.maxOf { it.formality }
        return abs(maxFormality - minFormality) <= 4
    }

    fun filterAvailableForStylist(
        garments: List<Garment>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Garment> = garments.filter { !it.archived && !isResting(it, nowMillis) }

    fun curateDailyLook(
        garments: List<Garment>,
        weather: WeatherSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyLookRecommendation? {
        val available = filterAvailableForStylist(garments, nowMillis)
        if (available.isEmpty()) return null

        val targetThermal = when {
            weather.temperatureC <= 11.0 -> 4
            weather.temperatureC <= 19.0 -> 3
            else -> 1
        }

        fun scoreThermal(g: Garment): Int = 5 - abs(g.thermalWeight - targetThermal)

        val tops = available
            .filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.TOP }
            .sortedByDescending { scoreThermal(it) }
        val bottoms = available
            .filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.BOTTOM }
            .sortedByDescending { scoreThermal(it) }
        val outerwear = available
            .filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.OUTERWEAR }
            .sortedByDescending { scoreThermal(it) }
        val shoes = available
            .filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.SHOES }
            .sortedByDescending { scoreThermal(it) }
        val accessories = available
            .filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.ACCESSORIES }

        val selected = mutableListOf<Garment>()
        val anchorTop = tops.firstOrNull()
        if (anchorTop != null) selected.add(anchorTop)

        // Choose bottom maximizing harmony & formality compatibility with top
        val chosenBottom = bottoms.maxByOrNull { candidate ->
            val testSet = selected + candidate
            val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(testSet.map { it.colorHex }).score
            val formalityBonus = if (isFormalityCompatible(testSet)) 15 else -25
            harmony + formalityBonus + scoreThermal(candidate) * 2
        }
        if (chosenBottom != null) selected.add(chosenBottom)

        // Include outerwear if cold, rainy, or mild evening
        if (weather.isCold || weather.isRainy || weather.temperatureC <= 18.5) {
            val chosenOuter = outerwear.maxByOrNull { candidate ->
                val testSet = selected + candidate
                val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(testSet.map { it.colorHex }).score
                val formalityBonus = if (isFormalityCompatible(testSet)) 15 else -25
                harmony + formalityBonus + scoreThermal(candidate) * 3
            }
            if (chosenOuter != null) selected.add(chosenOuter)
        }

        val chosenShoes = shoes.maxByOrNull { candidate ->
            val testSet = selected + candidate
            val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(testSet.map { it.colorHex }).score
            val formalityBonus = if (isFormalityCompatible(testSet)) 15 else -20
            harmony + formalityBonus
        }
        if (chosenShoes != null) selected.add(chosenShoes)

        if (accessories.isNotEmpty() && selected.size < 5) {
            val chosenAcc = accessories.maxByOrNull { candidate ->
                ColorHarmonyEngine.evaluateOutfitHarmony((selected + candidate).map { it.colorHex }).score
            }
            if (chosenAcc != null) selected.add(chosenAcc)
        }

        if (selected.isEmpty()) {
            selected.add(available.first())
        }

        val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(selected.map { it.colorHex })
        val avgFormality = selected.map { it.formality }.average().toInt().coerceIn(1, 10)
        val lookTitle = when {
            weather.isRainy -> "Eleganza Impermeabile"
            weather.isCold -> "Stratificazione Invernale"
            weather.isHot -> "Essenzialita Estiva"
            avgFormality >= 7 -> "Rigore Sartoriale"
            else -> "Equilibrio Quotidiano"
        }

        val fabricsSummary = selected.map { it.fabric }.distinct().take(3).joinToString(", ")
        val rationale = "Selezione basata su ${weather.city} (${weather.temperatureC.toInt()} C, ${weather.conditionDescription.lowercase()}) " +
            "con fibre $fabricsSummary e armonia ${harmony.harmonyType.lowercase()}."

        return DailyLookRecommendation(
            title = lookTitle,
            garments = selected,
            harmonyScore = harmony.score,
            harmonyType = harmony.harmonyType,
            formalityAverage = avgFormality,
            thermalAdvice = weather.thermalAdvice,
            editorialRationale = rationale
        )
    }
}
