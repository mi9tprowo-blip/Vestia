package com.example

import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.domain.WardrobeBackupManager
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentStyleTag
import com.example.model.WeatherSnapshot
import com.example.notifications.VestiaNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VestiaBugfixUnitTest {

    private fun sampleWeather(city: String = "Milano", tempC: Double = 16.0) = WeatherSnapshot(
        city = city,
        temperatureC = tempC,
        conditionDescription = "Sereno",
        isCold = tempC <= 12.0,
        isHot = tempC >= 25.0,
        isRainy = false,
        thermalAdvice = "Strati leggeri consigliati."
    )

    @Test
    fun parseHexColor_rejectsNegativeAndMalformedStrings() {
        val fallback = ColorHarmonyEngine.parseHexColor("#ABCDEF")
        assertEquals(fallback, ColorHarmonyEngine.parseHexColor("-12345", fallback))
        assertEquals(fallback, ColorHarmonyEngine.parseHexColor("zzzzzz", fallback))
        assertEquals(fallback, ColorHarmonyEngine.parseHexColor("#12345", fallback))
        assertNotEquals(fallback, ColorHarmonyEngine.parseHexColor("#1C2430", fallback))
    }

    @Test
    fun ciede2000_neverReturnsNaNForExtremeColors() {
        val black = ColorHarmonyEngine.hexToLab("#000000")
        val white = ColorHarmonyEngine.hexToLab("#FFFFFF")
        val red = ColorHarmonyEngine.hexToLab("#FF0000")
        val cyan = ColorHarmonyEngine.hexToLab("#00FFFF")
        assertFalse(ColorHarmonyEngine.ciede2000(black, white).isNaN())
        assertFalse(ColorHarmonyEngine.ciede2000(red, cyan).isNaN())
        assertTrue(ColorHarmonyEngine.ciede2000(black, white) > 50.0)
    }

    @Test
    fun atelierCare_plainWoolRests24hAndNobleWoolRests48h() {
        assertEquals(48, AtelierCareEngine.requiredRestHours("Lana Vergine"))
        assertEquals(48, AtelierCareEngine.requiredRestHours("Cashmere"))
        assertEquals(24, AtelierCareEngine.requiredRestHours("Lana"))
        assertEquals(24, AtelierCareEngine.requiredRestHours("Lana Merino"))
        assertEquals(0, AtelierCareEngine.requiredRestHours("Cotone"))
    }

    @Test
    fun wardrobeInsights_mergesColorNamesCaseInsensitively() {
        val garments = listOf(
            Garment(id = "1", name = "A", colorName = "Blu Notte", colorHex = "#1C2430"),
            Garment(id = "2", name = "B", colorName = "blu notte ", colorHex = "#1C2430"),
            Garment(id = "3", name = "C", colorName = "Avorio", colorHex = "#F5F2EB")
        )
        val insights = AtelierCareEngine.analyzeWardrobeInsights(garments)
        assertEquals(2, insights.colorPalette.size)
        val blu = insights.colorPalette.first { it.colorName.equals("Blu Notte", ignoreCase = true) }
        assertEquals(2, blu.count)
    }

    @Test
    fun packingCapsule_returnsZeroOutfitsWhenMissingTopOrBottom() {
        val onlyTops = listOf(
            Garment(id = "t1", name = "Camicia", category = GarmentCategory.TOP.name, colorHex = "#FFFFFF")
        )
        val result = AtelierCareEngine.generatePackingCapsule(
            garments = onlyTops,
            days = 3,
            destination = "Roma",
            weather = sampleWeather("Roma", 20.0)
        )
        assertEquals(0, result.estimatedOutfitsCount)
    }

    @Test
    fun backupManager_rejectsTraversalDotAndNonImageExtensions() {
        assertNull(WardrobeBackupManager.sanitizeFilename("."))
        assertNull(WardrobeBackupManager.sanitizeFilename(".."))
        assertNull(WardrobeBackupManager.sanitizeFilename(".hidden"))
        assertEquals("cutout_abc.png", WardrobeBackupManager.sanitizeFilename("cutout_abc.png"))
        assertTrue(WardrobeBackupManager.isAllowedImageName("cutout_abc.png"))
        assertTrue(WardrobeBackupManager.isAllowedImageName("orig_123.jpg"))
        assertFalse(WardrobeBackupManager.isAllowedImageName("payload.sh"))
        assertFalse(WardrobeBackupManager.isAllowedImageName("manifest.json"))
    }

    @Test
    fun cutoutEngine_extractsTokenForEditedAndOriginalFiles() {
        assertEquals("abc123", GarmentCutoutEngine.extractCutoutToken("cutout_abc123.png"))
        assertEquals("abc123", GarmentCutoutEngine.extractCutoutToken("cutout_edit_abc123.png"))
        assertEquals("abc123", GarmentCutoutEngine.extractCutoutToken("orig_abc123.jpg"))
    }

    @Test
    fun notificationManager_validatesChannelsAndStableRequestCodes() {
        assertTrue(VestiaNotificationManager.isValidChannel(VestiaNotificationManager.CHANNEL_DAILY_LOOK))
        assertTrue(VestiaNotificationManager.isValidChannel(VestiaNotificationManager.CHANNEL_ATELIER_CARE))
        assertFalse(VestiaNotificationManager.isValidChannel("evil_channel"))
        val code1 = VestiaNotificationManager.fiberRestRequestCode("loc_123456")
        val code2 = VestiaNotificationManager.fiberRestRequestCode("loc_123456")
        assertEquals(code1, code2)
        assertTrue(code1 >= 5000)
    }

    @Test
    fun styleTag_normalizesItalianAliasesAndLimitsToEight() {
        val tags = GarmentStyleTag.normalize(
            listOf("elegante", "ufficio", "invernale", "ESTATE", "chiC", "formale", "SERA", "travel", "capsule", "relaxed")
        )
        assertTrue(tags.contains(GarmentStyleTag.FORMAL.name))
        assertTrue(tags.contains(GarmentStyleTag.BUSINESS.name))
        assertTrue(tags.contains(GarmentStyleTag.WINTER.name))
        assertTrue(tags.contains(GarmentStyleTag.SMART_CASUAL.name))
        assertEquals(8, tags.size)
    }
}
