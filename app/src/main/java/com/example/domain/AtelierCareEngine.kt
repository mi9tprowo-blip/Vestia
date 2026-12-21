package com.example.domain

import com.example.model.ColorBucketStat
import com.example.model.DailyLookRecommendation
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.PackingCapsuleResult
import com.example.model.WardrobeInsights
import com.example.model.WeatherSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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
        "seta", "silk", "lino", "linen", "merino", "lana merino", "lana", "raso"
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
    ): List<Garment> = garments.filter { !it.archived && !it.inLaundry && !isResting(it, nowMillis) }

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
            weather.isHot -> "Essenzialità Estiva"
            avgFormality >= 7 -> "Rigore Sartoriale"
            else -> "Equilibrio Quotidiano"
        }

        val fabricsSummary = selected.map { it.fabric }.distinct().take(3).joinToString(", ")
        val rationale = "Selezione basata su ${weather.city} (${weather.temperatureC.roundToInt()}°C, ${weather.conditionDescription.lowercase()}) " +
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

    /**
     * Generates a fresh, high-harmony outfit combination for the Fitting Room carousels.
     * Supports optional style mood filtering (e.g. FORMAL, CASUAL, WINTER, SUMMER),
     * layers Outerwear naturally over Top when weather or mood calls for it,
     * and rotates cleanly across distinct top-scoring outfits without repeating the current one.
     */
    fun generateOutfitCombination(
        garments: List<Garment>,
        weather: WeatherSnapshot,
        preferredTag: String? = null,
        includeOuterwear: Boolean? = null,
        previousSignatures: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis()
    ): Map<GarmentCategory, Garment> {
        val active = garments.filter { !it.archived && !it.inLaundry }
        if (active.isEmpty()) return emptyMap()

        val rested = active.filter { !isResting(it, nowMillis) }.ifEmpty { active }
        val pool = if (preferredTag.isNullOrBlank()) {
            rested
        } else {
            val tagged = rested.filter { g -> g.styleTags.any { it.equals(preferredTag, ignoreCase = true) } }
            if (tagged.size >= 2) tagged else rested
        }

        val tops = pool.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.TOP }
            .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.TOP } }
        val bottoms = pool.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.BOTTOM }
            .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.BOTTOM } }
        val outerwear = pool.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.OUTERWEAR }
            .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.OUTERWEAR } }
        val shoes = pool.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.SHOES }
            .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.SHOES } }
        val accessories = pool.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.ACCESSORIES }
            .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == GarmentCategory.ACCESSORIES } }

        val wantOuterwear = includeOuterwear
            ?: (outerwear.isNotEmpty() && (weather.isCold || weather.isRainy || weather.temperatureC <= 20.0 || preferredTag == "WINTER" || preferredTag == "FORMAL"))

        val targetThermal = when {
            preferredTag == "WINTER" -> 4
            preferredTag == "SUMMER" -> 1
            weather.temperatureC <= 11.0 -> 4
            weather.temperatureC <= 19.0 -> 3
            else -> 1
        }

        data class ScoredCombo(val map: Map<GarmentCategory, Garment>, val score: Int, val signature: String)

        val candidates = mutableListOf<ScoredCombo>()
        val topChoices = tops.take(8).ifEmpty { listOf(null) }
        val bottomChoices = bottoms.take(8).ifEmpty { listOf(null) }
        val outerChoices: List<Garment?> = if (wantOuterwear && outerwear.isNotEmpty()) {
            outerwear.take(6)
        } else {
            listOf(null)
        }

        for (t in topChoices) {
            for (b in bottomChoices) {
                for (o in outerChoices) {
                    val combo = linkedMapOf<GarmentCategory, Garment>()
                    if (t != null) combo[GarmentCategory.TOP] = t
                    if (b != null) combo[GarmentCategory.BOTTOM] = b
                    if (o != null) combo[GarmentCategory.OUTERWEAR] = o

                    val baseList = combo.values.toList()
                    if (baseList.isEmpty()) continue

                    val bestShoe = shoes.maxByOrNull { s ->
                        val test = baseList + s
                        ColorHarmonyEngine.evaluateOutfitHarmony(test.map { it.colorHex }).score +
                            (if (isFormalityCompatible(test)) 14 else -20) +
                            (if (!s.photoUri.isNullOrBlank()) 4 else 0)
                    }
                    if (bestShoe != null) combo[GarmentCategory.SHOES] = bestShoe

                    if (accessories.isNotEmpty()) {
                        val bestAcc = accessories.maxByOrNull { a ->
                            ColorHarmonyEngine.evaluateOutfitHarmony((combo.values + a).map { it.colorHex }).score
                        }
                        if (bestAcc != null) combo[GarmentCategory.ACCESSORIES] = bestAcc
                    }

                    val finalList = combo.values.toList()
                    val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(finalList.map { it.colorHex }).score
                    val formalityBonus = if (isFormalityCompatible(finalList)) 18 else -25
                    val thermalBonus = finalList.sumOf { 4 - abs(it.thermalWeight - targetThermal) }
                    val photoBonus = finalList.count { !it.photoUri.isNullOrBlank() } * 6
                    val tagBonus = if (!preferredTag.isNullOrBlank()) {
                        finalList.count { g -> g.styleTags.any { it.equals(preferredTag, ignoreCase = true) } } * 8
                    } else 0
                    val sig = finalList.map { it.id }.sorted().joinToString("|")

                    candidates.add(
                        ScoredCombo(
                            map = combo,
                            score = harmony + formalityBonus + thermalBonus + photoBonus + tagBonus,
                            signature = sig
                        )
                    )
                }
            }
        }

        val ranked = candidates
            .distinctBy { it.signature }
            .sortedByDescending { it.score }

        if (ranked.isEmpty()) return emptyMap()
        val fresh = ranked.firstOrNull { it.signature !in previousSignatures }
        return (fresh ?: ranked.first()).map
    }

    /**
     * Generates a high-harmony outfit specifically anchored around a chosen garment
     * (e.g. rediscovering a "forgotten" garment straight into the 3D Fitting Room).
     */
    fun generateOutfitAnchoredOn(
        anchor: Garment,
        garments: List<Garment>,
        weather: WeatherSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): Map<GarmentCategory, Garment> {
        val anchorCat = GarmentCategory.fromRaw(anchor.category)
        val active = garments.filter { !it.archived && !it.inLaundry && it.id != anchor.id }
        val rested = active.filter { !isResting(it, nowMillis) }.ifEmpty { active }
        val result = linkedMapOf<GarmentCategory, Garment>()
        result[anchorCat] = anchor

        val desiredCategories = buildList {
            if (anchorCat != GarmentCategory.TOP) add(GarmentCategory.TOP)
            if (anchorCat != GarmentCategory.BOTTOM) add(GarmentCategory.BOTTOM)
            if (anchorCat != GarmentCategory.OUTERWEAR && (weather.isCold || weather.isRainy || weather.temperatureC <= 19.5)) {
                add(GarmentCategory.OUTERWEAR)
            }
            if (anchorCat != GarmentCategory.SHOES) add(GarmentCategory.SHOES)
            if (anchorCat != GarmentCategory.ACCESSORIES) add(GarmentCategory.ACCESSORIES)
        }

        for (cat in desiredCategories) {
            val pool = rested.filter { GarmentCategory.fromRaw(it.category) == cat }
                .ifEmpty { active.filter { GarmentCategory.fromRaw(it.category) == cat } }
            val currentList = result.values.toList()
            val best = pool.maxByOrNull { candidate ->
                val test = currentList + candidate
                val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(test.map { it.colorHex }).score
                val formalityBonus = if (isFormalityCompatible(test)) 16 else -22
                val photoBonus = if (!candidate.photoUri.isNullOrBlank()) 5 else 0
                harmony + formalityBonus + photoBonus
            }
            if (best != null) {
                result[cat] = best
            }
        }
        return result
    }

    /**
     * Computes Quiet Luxury wardrobe longevity & rotation analytics:
     * most-worn anchors, forgotten garments (untouched >= 30 days or never worn),
     * real color distribution, and photo cataloging coverage.
     */
    fun analyzeWardrobeInsights(
        garments: List<Garment>,
        nowMillis: Long = System.currentTimeMillis()
    ): WardrobeInsights {
        val active = garments.filter { !it.archived }
        val total = active.size
        val inLaundryCount = active.count { it.inLaundry }
        val restingCount = active.count { !it.inLaundry && isResting(it, nowMillis) }
        val withPhotoCount = active.count { !it.photoUri.isNullOrBlank() }
        val photoCoverage = if (total == 0) 0 else ((withPhotoCount * 100f) / total).roundToInt()

        val wornAtLeastOnce = active.count { it.wearCount > 0 }
        val rotationPercent = if (total == 0) 0 else ((wornAtLeastOnce * 100f) / total).roundToInt()

        val mostWorn = active
            .filter { it.wearCount > 0 }
            .sortedByDescending { it.wearCount }
            .take(4)

        val thirtyDaysMillis = 30L * 24L * 3_600_000L
        val forgotten = active
            .filter { g ->
                !g.inLaundry && (
                    g.wearCount == 0 ||
                        (g.lastWornAt != null && (nowMillis - g.lastWornAt.toDate().time) >= thirtyDaysMillis)
                    )
            }
            .sortedWith(
                compareBy<Garment> { it.wearCount }
                    .thenBy { it.lastWornAt?.toDate()?.time ?: 0L }
            )
            .take(8)

        val colorPalette = active
            .groupBy { it.colorName.trim().ifBlank { "Neutro" }.lowercase() }
            .map { (_, items) ->
                val displayName = items.first().colorName.trim().ifBlank { "Neutro" }
                    .replaceFirstChar { it.uppercase() }
                ColorBucketStat(
                    colorName = displayName,
                    colorHex = items.first().colorHex,
                    count = items.size,
                    fraction = if (total == 0) 0f else items.size.toFloat() / total.toFloat()
                )
            }
            .sortedByDescending { it.count }
            .take(6)

        val categoryCounts = GarmentCategory.entries.associateWith { cat ->
            active.count { GarmentCategory.fromRaw(it.category) == cat }
        }

        return WardrobeInsights(
            totalActive = total,
            inLaundryCount = inLaundryCount,
            restingCount = restingCount,
            photoCoveragePercent = photoCoverage,
            rotationPercent = rotationPercent,
            mostWorn = mostWorn,
            forgottenGarments = forgotten,
            colorPalette = colorPalette,
            categoryCounts = categoryCounts
        )
    }

    /**
     * Generates an optimized compact travel Packing Capsule for the destination, trip length,
     * and live weather, maximizing mix-and-match outfits with minimal luggage weight.
     */
    fun generatePackingCapsule(
        garments: List<Garment>,
        days: Int,
        destination: String,
        weather: WeatherSnapshot,
        styleTag: String? = null
    ): PackingCapsuleResult {
        val cleanDays = days.coerceIn(1, 14)
        val available = garments.filter { !it.archived && !it.inLaundry }
        val targetThermal = when {
            weather.temperatureC <= 10.0 -> 4
            weather.temperatureC <= 18.0 -> 3
            else -> 1
        }

        val desiredTops = when {
            cleanDays <= 2 -> 2
            cleanDays <= 4 -> 3
            cleanDays <= 7 -> 4
            else -> 5
        }
        val desiredBottoms = when {
            cleanDays <= 3 -> 2
            cleanDays <= 7 -> 3
            else -> 4
        }
        val desiredOuter = if (weather.isCold || weather.isRainy || weather.temperatureC <= 19.0) {
            if (cleanDays >= 5) 2 else 1
        } else {
            if (cleanDays >= 4) 1 else 0
        }
        val desiredShoes = if (cleanDays >= 4) 2 else 1
        val desiredAcc = if (cleanDays >= 3) 1 else 0

        fun rankPool(cat: GarmentCategory, existing: List<Garment>, limit: Int): List<Garment> {
            if (limit <= 0) return emptyList()
            val pool = available.filter { GarmentCategory.fromRaw(it.category) == cat }.toMutableList()
            val picked = mutableListOf<Garment>()
            repeat(limit) {
                val best = pool.maxByOrNull { candidate ->
                    val test = existing + picked + candidate
                    val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(test.map { it.colorHex }).score
                    val thermalScore = (5 - abs(candidate.thermalWeight - targetThermal)) * 4
                    val tagBonus = if (!styleTag.isNullOrBlank() &&
                        candidate.styleTags.any { it.equals(styleTag, ignoreCase = true) }
                    ) 18 else 0
                    val photoBonus = if (!candidate.photoUri.isNullOrBlank()) 4 else 0
                    harmony + thermalScore + tagBonus + photoBonus
                } ?: return@repeat
                picked.add(best)
                pool.remove(best)
            }
            return picked
        }

        val capsule = mutableListOf<Garment>()
        val bottoms = rankPool(GarmentCategory.BOTTOM, capsule, desiredBottoms)
        capsule.addAll(bottoms)
        val tops = rankPool(GarmentCategory.TOP, capsule, desiredTops)
        capsule.addAll(tops)
        val outer = rankPool(GarmentCategory.OUTERWEAR, capsule, desiredOuter)
        capsule.addAll(outer)
        val shoes = rankPool(GarmentCategory.SHOES, capsule, desiredShoes)
        capsule.addAll(shoes)
        val acc = rankPool(GarmentCategory.ACCESSORIES, capsule, desiredAcc)
        capsule.addAll(acc)

        val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(capsule.map { it.colorHex })
        val combinations = if (tops.isEmpty() || bottoms.isEmpty()) {
            0
        } else {
            tops.size * bottoms.size * max(1, outer.size + 1)
        }
        val advice = buildString {
            append("${destination} (${weather.temperatureC.roundToInt()}°C, ${weather.conditionDescription.lowercase()}): ")
            if (weather.isRainy) append("incluso capospalla protettivo per pioggia. ")
            else if (weather.isCold) append("privilegiate fibre termiche per stratificazione. ")
            else if (weather.isHot) append("capi leggeri e traspiranti per il clima caldo. ")
            else append("capsula versatile quattro stagioni ad alta abbinabilità. ")
            if (combinations > 0) {
                append("${capsule.size} capi generano fino a $combinations look completi.")
            } else {
                append("${capsule.size} capi selezionati (aggiunga almeno un top e un bottom per stimare i look completi).")
            }
        }

        return PackingCapsuleResult(
            destination = destination,
            days = cleanDays,
            weather = weather,
            garments = capsule,
            estimatedOutfitsCount = combinations,
            harmonyScore = harmony.score,
            harmonyType = harmony.harmonyType,
            advice = advice
        )
    }
}


