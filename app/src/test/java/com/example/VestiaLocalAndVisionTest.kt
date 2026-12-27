package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.GeminiStylistRepository
import com.example.data.local.LocalGarmentEntity
import com.example.data.local.LocalSavedOutfitEntity
import com.example.data.local.LocalStyleProfileEntity
import com.example.data.local.LocalWardrobeDatabase
import com.example.data.local.OutfitCalendarEntryEntity
import com.example.domain.GarmentCutoutEngine
import com.example.domain.WardrobeBackupManager
import com.example.model.ArmocromiaSeason
import com.example.model.BodySilhouette
import com.example.model.GarmentCaptureMode
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentVisibility
import com.example.model.MannequinModel
import com.example.model.NormalizedCropBox
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class VestiaLocalAndVisionTest {

    @Test
    fun parseGarmentAnalysisJson_multiItemWornPhotoNormalizesCropAndUncertainFields() {
        val json = """
            {
              "sceneNote": "Outfit business fotografato allo specchio.",
              "detectedItems": [
                {
                  "name": "Blazer Doppiopetto Blu Notte",
                  "category": "OUTERWEAR",
                  "subcategory": "Blazer",
                  "fabric": "Lana Vergine",
                  "colorHex": "#1c2430",
                  "colorName": "Blu Notte",
                  "season": "ALL_SEASON",
                  "formality": 8,
                  "thermalWeight": 3,
                  "careGuide": "Riposo 48h.",
                  "editorialNotes": "Taglio sartoriale.",
                  "styleTags": ["FORMAL", "BUSINESS"],
                  "visibility": "WORN_ON_PERSON",
                  "confidence": 84,
                  "cropBox": {"ymin": 120, "xmin": 180, "ymax": 620, "xmax": 820},
                  "uncertainFields": ["fabric", "season", "FABRIC"]
                },
                {
                  "name": "Pantalone Antracite",
                  "category": "BOTTOM",
                  "subcategory": "Pantalone",
                  "fabric": "Lana Fredda",
                  "colorHex": "#2A2B2E",
                  "colorName": "Antracite",
                  "season": "ALL_SEASON",
                  "formality": 8,
                  "thermalWeight": 3,
                  "careGuide": "Gruccia con pinze.",
                  "editorialNotes": "Tagliato sotto il ginocchio.",
                  "styleTags": ["FORMAL"],
                  "visibility": "PARTIAL",
                  "confidence": 62,
                  "cropBox": {"ymin": 540, "xmin": 240, "ymax": 990, "xmax": 760},
                  "uncertainFields": ["length", "thermalWeight"]
                }
              ]
            }
        """.trimIndent()

        val result = GeminiStylistRepository.parseGarmentAnalysisJson(json, GarmentCaptureMode.WORN)
        assertEquals(2, result.items.size)
        assertEquals("Outfit business fotografato allo specchio.", result.sceneNote)

        val blazer = result.items[0]
        assertEquals(GarmentCategory.OUTERWEAR, blazer.category)
        assertEquals("#1C2430", blazer.colorHex)
        assertEquals(GarmentVisibility.WORN_ON_PERSON, blazer.visibility)
        assertEquals(84, blazer.confidence)
        assertNotNull(blazer.cropBox)
        assertEquals(0.12f, blazer.cropBox!!.ymin, 0.001f)
        assertEquals(0.82f, blazer.cropBox!!.xmax, 0.001f)
        assertEquals(listOf("Tessuto", "Stagione"), blazer.uncertainFields)

        val pants = result.items[1]
        assertEquals(GarmentVisibility.PARTIAL, pants.visibility)
        assertTrue(pants.visibilityNote.isNotBlank())
        assertEquals(listOf("Taglio", "Peso termico"), pants.uncertainFields)
    }

    @Test
    fun parseGarmentAnalysisJson_supportsLegacyFlatObjectAndCloseupFloatCrop() {
        val json = """
            {
              "name": "Maglia Costina Cashmere",
              "category": "TOP",
              "subcategory": "Maglia",
              "fabric": "Cashmere",
              "colorHex": "invalid",
              "colorName": "Tortora",
              "season": "AUTUMN_WINTER",
              "formality": 6,
              "thermalWeight": 4,
              "cropBox": {"ymin": 0.1, "xmin": 0.15, "ymax": 0.85, "xmax": 0.9}
            }
        """.trimIndent()

        val result = GeminiStylistRepository.parseGarmentAnalysisJson(json, GarmentCaptureMode.CLOSEUP)
        assertEquals(1, result.items.size)
        val item = result.primaryItem!!
        assertEquals("#111111", item.colorHex)
        assertEquals(GarmentVisibility.CLOSEUP_FABRIC, item.visibility)
        assertTrue(item.visibility.prefersCroppedCard())
        assertEquals(0.1f, item.cropBox!!.ymin, 0.001f)
        assertEquals(0.9f, item.cropBox!!.xmax, 0.001f)
        assertTrue(item.styleTags.isNotEmpty())
    }

    @Test
    fun normalizedCropBox_rejectsDegenerateAndClampsBounds() {
        assertNull(NormalizedCropBox(0.5f, 0.5f, 0.52f, 0.52f).normalizedOrNull())
        assertNull(NormalizedCropBox(Float.NaN, 0f, 0.5f, 0.5f).normalizedOrNull())

        val full = NormalizedCropBox(0f, 0f, 1f, 1f)
        assertTrue(full.isNearlyFullFrame())

        val box = NormalizedCropBox(0.2f, 0.25f, 0.8f, 0.75f)
        assertFalse(box.isNearlyFullFrame())
        val pixels = box.toPixelBounds(imageWidth = 1000, imageHeight = 1000, paddingFraction = 0.0f)
        assertNotNull(pixels)
        assertEquals(250, pixels!!.left)
        assertEquals(200, pixels.top)
        assertEquals(500, pixels.width)
        assertEquals(600, pixels.height)
    }

    @Test
    fun cutoutEngine_extractsTokenForCroppedCardFiles() {
        assertEquals("xyz789", GarmentCutoutEngine.extractCutoutToken("crop_xyz789.jpg"))
        assertEquals("xyz789", GarmentCutoutEngine.extractCutoutToken("cutout_xyz789.png"))
    }

    @Test
    fun migration2To3_preservesExistingGarmentsAndCreatesProfileAndOutfitTables() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_2_3.db"
        context.deleteDatabase(dbName)

        // Create a real v2 SQLite database manually with existing garment + calendar rows
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `local_garments` (" +
                            "`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                            "`category` TEXT NOT NULL, `subcategory` TEXT NOT NULL, `fabric` TEXT NOT NULL, " +
                            "`brand` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `colorName` TEXT NOT NULL, " +
                            "`season` TEXT NOT NULL, `formality` INTEGER NOT NULL, `thermalWeight` INTEGER NOT NULL, " +
                            "`careGuide` TEXT NOT NULL, `editorialNotes` TEXT NOT NULL, `photoUri` TEXT, " +
                            "`styleTagsCsv` TEXT NOT NULL, `archived` INTEGER NOT NULL, `inLaundry` INTEGER NOT NULL DEFAULT 0, " +
                            "`wearCount` INTEGER NOT NULL, `lastWornAtMillis` INTEGER, " +
                            "`createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_garments_userId` ON `local_garments` (`userId`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_garments_userId_category` ON `local_garments` (`userId`, `category`)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `outfit_calendar_entries` (" +
                            "`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `dateIso` TEXT NOT NULL, " +
                            "`title` TEXT NOT NULL, `outfitId` TEXT, `garmentIdsCsv` TEXT NOT NULL, " +
                            "`isPlanned` INTEGER NOT NULL, `weatherNote` TEXT NOT NULL, " +
                            "`createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_outfit_calendar_entries_userId_dateIso` " +
                            "ON `outfit_calendar_entries` (`userId`, `dateIso`)"
                    )
                    db.execSQL(
                        "INSERT INTO `local_garments` VALUES ('g1','u1','Cappotto','OUTERWEAR','Cappotto','Cashmere'," +
                            "'Atelier','#1C2430','Blu Notte','AUTUMN_WINTER',8,5,'Riposo 48h','Nota',NULL,'FORMAL',0,0,1,NULL,1000,1000)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.close()
        helper.close()

        // Open with Room v3 + MIGRATION_2_3
        val roomDb = Room.databaseBuilder(context, LocalWardrobeDatabase::class.java, dbName)
            .addMigrations(LocalWardrobeDatabase.MIGRATION_1_2, LocalWardrobeDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val garments = roomDb.localGarmentDao().getGarmentsForUserOnce("u1")
            assertEquals(1, garments.size)
            assertEquals("Cappotto", garments.first().name)

            roomDb.localProfileDao().upsertProfile(
                LocalStyleProfileEntity(
                    userId = "u1",
                    displayName = "Elena",
                    email = "elena@example.com",
                    season = ArmocromiaSeason.AUTUMN.name,
                    silhouette = BodySilhouette.TAILORED.name,
                    mannequinModel = MannequinModel.FEMME.name,
                    city = "Torino",
                    dailyReminderEnabled = true,
                    dailyReminderHour = 8,
                    dailyReminderMinute = 15,
                    fiberRestAlertsEnabled = true,
                    createdAtMillis = 2000L,
                    updatedAtMillis = 2000L
                )
            )
            assertEquals("Torino", roomDb.localProfileDao().getProfileOnce("u1")?.city)

            roomDb.localOutfitDao().upsertOutfit(
                LocalSavedOutfitEntity(
                    id = "o1",
                    userId = "u1",
                    title = "Brera Sera",
                    occasion = "Sera",
                    garmentIdsCsv = "g1",
                    harmonyScore = 93,
                    harmonyType = "Analoga Calda",
                    weatherSummary = "14°C Sereno",
                    stylistNote = "Eleganza essenziale.",
                    wornCount = 0,
                    createdAtMillis = 3000L,
                    updatedAtMillis = 3000L
                )
            )
            roomDb.localOutfitDao().incrementWornCount("o1", "u1", 4000L)
            assertEquals(1, roomDb.localOutfitDao().getOutfitById("o1", "u1")?.wornCount)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun backupManager_roundTripsV3ProfileOutfitsGarmentsAndAcceptsLegacyV2() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalWardrobeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
        val sampleImg = File(cutoutsDir, "crop_testroundtrip.jpg")
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        FileOutputStream(sampleImg).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()

        val zipFile = File(context.cacheDir, "vestia_v3_test.zip")
        val legacyZipFile = File(context.cacheDir, "vestia_v2_legacy_test.zip")
        try {
            val uid = "user_local_1"
            db.localGarmentDao().insertGarment(
                LocalGarmentEntity(
                    id = "g_1",
                    userId = uid,
                    name = "Blazer Tortora",
                    category = GarmentCategory.OUTERWEAR.name,
                    subcategory = "Blazer",
                    fabric = "Lana Vergine",
                    brand = "Atelier",
                    colorHex = "#4D463F",
                    colorName = "Tortora",
                    season = GarmentSeason.ALL_SEASON.name,
                    formality = 8,
                    thermalWeight = 3,
                    careGuide = "Riposo 48h",
                    editorialNotes = "Card ritagliata",
                    photoUri = Uri.fromFile(sampleImg).toString(),
                    styleTagsCsv = "FORMAL,BUSINESS",
                    archived = false,
                    inLaundry = false,
                    wearCount = 2,
                    lastWornAtMillis = 10_000L,
                    createdAtMillis = 5_000L,
                    updatedAtMillis = 10_000L
                )
            )
            db.localCalendarDao().upsertEntry(
                OutfitCalendarEntryEntity(
                    id = "${uid}_2026-12-27",
                    userId = uid,
                    dateIso = "2026-12-27",
                    title = "Mattina Atelier",
                    outfitId = "out_1",
                    garmentIdsCsv = "g_1",
                    isPlanned = false,
                    weatherNote = "Milano 10°C",
                    createdAtMillis = 9_000L
                )
            )
            db.localProfileDao().upsertProfile(
                LocalStyleProfileEntity(
                    userId = uid,
                    displayName = "Marco",
                    email = "marco@example.com",
                    season = ArmocromiaSeason.WINTER.name,
                    silhouette = BodySilhouette.ARCHITECTURAL.name,
                    mannequinModel = MannequinModel.HOMME.name,
                    city = "Bologna",
                    dailyReminderEnabled = false,
                    dailyReminderHour = 7,
                    dailyReminderMinute = 30,
                    fiberRestAlertsEnabled = true,
                    createdAtMillis = 1_000L,
                    updatedAtMillis = 2_000L
                )
            )
            db.localOutfitDao().upsertOutfit(
                LocalSavedOutfitEntity(
                    id = "out_1",
                    userId = uid,
                    title = "Completo Lunedì",
                    occasion = "Business",
                    garmentIdsCsv = "g_1",
                    harmonyScore = 91,
                    harmonyType = "Monocromatico",
                    weatherSummary = "10°C",
                    stylistNote = "Sobrio.",
                    wornCount = 3,
                    createdAtMillis = 3_000L,
                    updatedAtMillis = 4_000L
                )
            )

            // Export v3 ZIP
            val exportRes = WardrobeBackupManager.exportBackupZip(
                context = context,
                destinationUri = Uri.fromFile(zipFile),
                userId = uid,
                garmentDao = db.localGarmentDao(),
                calendarDao = db.localCalendarDao(),
                profileDao = db.localProfileDao(),
                outfitDao = db.localOutfitDao()
            )
            assertTrue(exportRes.isSuccess)
            val exportSummary = exportRes.getOrThrow()
            assertEquals(1, exportSummary.garmentCount)
            assertEquals(1, exportSummary.photoCount)
            assertEquals(1, exportSummary.outfitCount)
            assertTrue(exportSummary.profileRestored)

            // Clear all local tables and restore into a different user id
            db.clearAllTables()
            val targetUid = "user_local_restored"
            val importRes = WardrobeBackupManager.importBackupZip(
                context = context,
                sourceUri = Uri.fromFile(zipFile),
                userId = targetUid,
                garmentDao = db.localGarmentDao(),
                calendarDao = db.localCalendarDao(),
                profileDao = db.localProfileDao(),
                outfitDao = db.localOutfitDao()
            )
            assertTrue(importRes.isSuccess)
            val importSummary = importRes.getOrThrow()
            assertEquals(1, importSummary.garmentCount)
            assertEquals(1, importSummary.photoCount)
            assertEquals(1, importSummary.calendarCount)
            assertEquals(1, importSummary.outfitCount)
            assertTrue(importSummary.profileRestored)

            assertEquals("Bologna", db.localProfileDao().getProfileOnce(targetUid)?.city)
            assertEquals(MannequinModel.HOMME.name, db.localProfileDao().getProfileOnce(targetUid)?.mannequinModel)
            assertEquals("Completo Lunedì", db.localOutfitDao().getOutfitsForUserOnce(targetUid).first().title)
            assertEquals(3, db.localOutfitDao().getOutfitsForUserOnce(targetUid).first().wornCount)
            assertEquals("Blazer Tortora", db.localGarmentDao().getGarmentsForUserOnce(targetUid).first().name)

            // Backward compatibility: legacy v2 ZIP without profile/outfits
            ZipOutputStream(FileOutputStream(legacyZipFile)).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(
                    """
                    {
                      "schemaVersion": 2,
                      "garments": [
                        {"id": "legacy_1", "name": "Camicia Bianca", "category": "TOP", "colorHex": "#FFFFFF"}
                      ],
                      "calendarEntries": []
                    }
                    """.trimIndent().toByteArray(Charsets.UTF_8)
                )
                zip.closeEntry()
            }
            val legacyRes = WardrobeBackupManager.importBackupZip(
                context = context,
                sourceUri = Uri.fromFile(legacyZipFile),
                userId = "legacy_user",
                garmentDao = db.localGarmentDao(),
                calendarDao = db.localCalendarDao(),
                profileDao = db.localProfileDao(),
                outfitDao = db.localOutfitDao()
            )
            assertTrue(legacyRes.isSuccess)
            val legacySummary = legacyRes.getOrThrow()
            assertEquals(1, legacySummary.garmentCount)
            assertEquals(0, legacySummary.outfitCount)
            assertFalse(legacySummary.profileRestored)
        } finally {
            db.close()
            sampleImg.delete()
            zipFile.delete()
            legacyZipFile.delete()
        }
    }
}
