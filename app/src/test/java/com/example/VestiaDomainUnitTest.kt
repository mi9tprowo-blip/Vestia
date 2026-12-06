package com.example

import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.WeatherSnapshot
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class VestiaDomainUnitTest {

    private fun sampleWeather(city: String = "Milano", tempC: Double = 18.0) = WeatherSnapshot(
        city = city,
        temperatureC = tempC,
        conditionDescription = "Sereno",
        isRainy = false,
        isCold = tempC < 12.0,
        isHot = tempC > 25.0,
        thermalAdvice = "Strati leggeri consigliati."
    )

    @Test
    fun ciede2000_identicalColorsReturnZero() {
        val lab = ColorHarmonyEngine.hexToLab("#1C2430")
        val delta = ColorHarmonyEngine.ciede2000(lab, lab)
        assertEquals(0.0, delta, 0.0001)
    }

    @Test
    fun harmony_neutralsScoreHigh() {
        val eval = ColorHarmonyEngine.evaluateOutfitHarmony(listOf("#111111", "#F5F2EB", "#2A2B2E"))
        assertTrue(eval.score >= 90)
    }

    @Test
    fun atelierCare_cashmereRests48hAndSilkRests24h() {
        assertEquals(48, AtelierCareEngine.requiredRestHours("Cashmere"))
        assertEquals(48, AtelierCareEngine.requiredRestHours("Lana Vergine Super 120s"))
        assertEquals(24, AtelierCareEngine.requiredRestHours("Seta Naturale"))
        assertEquals(24, AtelierCareEngine.requiredRestHours("Lino Delave"))
        assertEquals(0, AtelierCareEngine.requiredRestHours("Cotone Egiziano"))
    }

    @Test
    fun atelierCare_detectsRestingGarment() {
        val now = System.currentTimeMillis()
        val wornTwoHoursAgo = Timestamp(Date(now - 2 * 3_600_000L))
        val cashmereCoat = Garment(
            id = "g1",
            name = "Cappotto Cashmere",
            fabric = "Cashmere",
            lastWornAt = wornTwoHoursAgo
        )
        assertTrue(AtelierCareEngine.isResting(cashmereCoat, now))
        assertTrue(AtelierCareEngine.restHoursRemaining(cashmereCoat, now) in 45..46)
    }

    @Test
    fun formalityCompatibility_enforcesFourPointWindow() {
        val tuxedo = Garment(id = "1", formality = 10)
        val blazer = Garment(id = "2", formality = 8)
        val shorts = Garment(id = "3", formality = 2)
        assertTrue(AtelierCareEngine.isFormalityCompatible(listOf(tuxedo, blazer)))
        assertFalse(AtelierCareEngine.isFormalityCompatible(listOf(tuxedo, shorts)))
    }

    @Test
    fun laundryExclusion_removesDirtyGarmentsFromStylistAndOutfits() {
        val cleanTop = Garment(
            id = "t1",
            name = "Camicia Pulita",
            category = GarmentCategory.TOP.name,
            colorHex = "#F5F2EB",
            inLaundry = false
        )
        val dirtyTop = Garment(
            id = "t2",
            name = "Maglia In Lavanderia",
            category = GarmentCategory.TOP.name,
            colorHex = "#111111",
            inLaundry = true
        )
        val bottom = Garment(
            id = "b1",
            name = "Pantalone Sartoriale",
            category = GarmentCategory.BOTTOM.name,
            colorHex = "#1C2430",
            inLaundry = false
        )

        val available = AtelierCareEngine.filterAvailableForStylist(listOf(cleanTop, dirtyTop, bottom))
        assertEquals(2, available.size)
        assertFalse(available.any { it.id == "t2" })

        val outfit = AtelierCareEngine.generateOutfitCombination(
            garments = listOf(cleanTop, dirtyTop, bottom),
            weather = sampleWeather()
        )
        assertEquals("t1", outfit[GarmentCategory.TOP]?.id)
    }

    @Test
    fun wardrobeInsights_computesRotationAndForgottenGarments() {
        val garments = listOf(
            Garment(id = "1", name = "Cappotto", category = GarmentCategory.OUTERWEAR.name, colorHex = "#111111", wearCount = 5, photoUri = "file:///cut1.png"),
            Garment(id = "2", name = "Camicia", category = GarmentCategory.TOP.name, colorHex = "#F5F2EB", wearCount = 0),
            Garment(id = "3", name = "Pantalone", category = GarmentCategory.BOTTOM.name, colorHex = "#1C2430", wearCount = 0, inLaundry = true)
        )
        val insights = AtelierCareEngine.analyzeWardrobeInsights(garments)
        assertEquals(3, insights.totalActive)
        assertEquals(1, insights.inLaundryCount)
        assertEquals(33, insights.photoCoveragePercent)
        assertEquals(33, insights.rotationPercent)
        assertEquals(1, insights.forgottenGarments.size)
        assertEquals("2", insights.forgottenGarments.first().id)
    }

    @Test
    fun packingCapsule_assemblesMultiDayCapsuleExcludingLaundry() {
        val garments = listOf(
            Garment(id = "o1", name = "Trench", category = GarmentCategory.OUTERWEAR.name, colorHex = "#B8A58C", thermalWeight = 3),
            Garment(id = "t1", name = "Maglia", category = GarmentCategory.TOP.name, colorHex = "#F5F2EB", thermalWeight = 3),
            Garment(id = "t2", name = "Camicia", category = GarmentCategory.TOP.name, colorHex = "#1C2430", thermalWeight = 2),
            Garment(id = "t3", name = "Polo Sporca", category = GarmentCategory.TOP.name, colorHex = "#8A6B42", inLaundry = true),
            Garment(id = "b1", name = "Chino", category = GarmentCategory.BOTTOM.name, colorHex = "#111111", thermalWeight = 3),
            Garment(id = "s1", name = "Mocassini", category = GarmentCategory.SHOES.name, colorHex = "#3E2C22", thermalWeight = 3)
        )
        val result = AtelierCareEngine.generatePackingCapsule(
            garments = garments,
            days = 3,
            destination = "Parigi",
            weather = sampleWeather("Parigi", 14.0),
            styleTag = null
        )
        assertTrue(result.garments.isNotEmpty())
        assertFalse(result.garments.any { it.id == "t3" })
        assertTrue(result.estimatedOutfitsCount >= 2)
    }
}
