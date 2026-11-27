package com.example

import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class VestiaDomainUnitTest {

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
}
