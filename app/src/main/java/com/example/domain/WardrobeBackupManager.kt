package com.example.domain

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.local.LocalCalendarDao
import com.example.data.local.LocalGarmentDao
import com.example.data.local.LocalGarmentEntity
import com.example.data.local.LocalOutfitDao
import com.example.data.local.LocalProfileDao
import com.example.data.local.LocalSavedOutfitEntity
import com.example.data.local.LocalStyleProfileEntity
import com.example.data.local.OutfitCalendarEntryEntity
import com.example.model.ArmocromiaSeason
import com.example.model.BodySilhouette
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.MannequinModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val BACKUP_TAG = "WardrobeBackupManager"
private const val MAX_ZIP_ENTRIES = 600
private const val MAX_SINGLE_FILE_BYTES = 12 * 1024 * 1024 // 12 MB safety cap
private const val MAX_MANIFEST_BYTES = 4 * 1024 * 1024 // 4 MB JSON cap
private const val MAX_TOTAL_ARCHIVE_BYTES = 200L * 1024L * 1024L // 200 MB Zip Bomb cap
private const val MAX_GARMENT_RECORDS = 1000
private const val MAX_CALENDAR_RECORDS = 2000
private const val MAX_OUTFIT_RECORDS = 1000
private val ALLOWED_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

data class BackupSummary(
    val garmentCount: Int,
    val photoCount: Int,
    val calendarCount: Int,
    val outfitCount: Int = 0,
    val profileRestored: Boolean = false
)

/**
 * Zero-permission Storage Access Framework (SAF) ZIP Backup & Restore manager.
 * Packages all local Room garments, outfit calendar history, and local cutout PNG/JPG files
 * into a single portable `.zip` archive with strict Zip Slip, Zip Bomb, and staging validation.
 */
object WardrobeBackupManager {

    suspend fun exportBackupZip(
        context: Context,
        destinationUri: Uri,
        userId: String,
        garmentDao: LocalGarmentDao,
        calendarDao: LocalCalendarDao,
        profileDao: LocalProfileDao? = null,
        outfitDao: LocalOutfitDao? = null
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val garments = garmentDao.getGarmentsForUserOnce(userId)
            val calendarEntries = calendarDao.getEntriesForUserOnce(userId)
            val profile = profileDao?.getProfileOnce(userId)
            val outfits = outfitDao?.getOutfitsForUserOnce(userId).orEmpty()

            val garmentsJson = JSONArray()
            val filesToArchive = linkedMapOf<String, File>()
            val usedArchiveNames = mutableSetOf<String>()

            garments.forEach { g ->
                var archivedImageName: String? = null
                val rawUri = g.photoUri
                if (!rawUri.isNullOrBlank()) {
                    val parsed = Uri.parse(rawUri)
                    if (parsed.scheme == "file" && parsed.path != null) {
                        val file = File(parsed.path!!)
                        if (file.exists() && file.isFile && file.length() <= MAX_SINGLE_FILE_BYTES) {
                            val safeName = uniqueImageFilename(file.name, g.id, usedArchiveNames)
                            if (safeName != null) {
                                archivedImageName = safeName
                                usedArchiveNames.add(safeName)
                                filesToArchive["cutouts/$safeName"] = file
                            }
                        }
                    }
                }

                garmentsJson.put(
                    JSONObject()
                        .put("id", g.id)
                        .put("name", g.name)
                        .put("category", g.category)
                        .put("subcategory", g.subcategory)
                        .put("fabric", g.fabric)
                        .put("brand", g.brand)
                        .put("colorHex", g.colorHex)
                        .put("colorName", g.colorName)
                        .put("season", g.season)
                        .put("formality", g.formality)
                        .put("thermalWeight", g.thermalWeight)
                        .put("careGuide", g.careGuide)
                        .put("editorialNotes", g.editorialNotes)
                        .put("photoFileName", archivedImageName ?: JSONObject.NULL)
                        .put("styleTagsCsv", g.styleTagsCsv)
                        .put("archived", g.archived)
                        .put("inLaundry", g.inLaundry)
                        .put("wearCount", g.wearCount)
                        .put("lastWornAtMillis", g.lastWornAtMillis ?: JSONObject.NULL)
                        .put("createdAtMillis", g.createdAtMillis)
                        .put("updatedAtMillis", g.updatedAtMillis)
                )
            }

            val calendarJson = JSONArray()
            calendarEntries.forEach { e ->
                calendarJson.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("dateIso", e.dateIso)
                        .put("title", e.title)
                        .put("outfitId", e.outfitId ?: JSONObject.NULL)
                        .put("garmentIdsCsv", e.garmentIdsCsv)
                        .put("isPlanned", e.isPlanned)
                        .put("weatherNote", e.weatherNote)
                        .put("createdAtMillis", e.createdAtMillis)
                )
            }

            val outfitsJson = JSONArray()
            outfits.forEach { o ->
                outfitsJson.put(
                    JSONObject()
                        .put("id", o.id)
                        .put("title", o.title)
                        .put("occasion", o.occasion)
                        .put("garmentIdsCsv", o.garmentIdsCsv)
                        .put("harmonyScore", o.harmonyScore)
                        .put("harmonyType", o.harmonyType)
                        .put("weatherSummary", o.weatherSummary)
                        .put("stylistNote", o.stylistNote)
                        .put("wornCount", o.wornCount)
                        .put("createdAtMillis", o.createdAtMillis)
                        .put("updatedAtMillis", o.updatedAtMillis)
                )
            }

            val manifest = JSONObject()
                .put("schemaVersion", 3)
                .put("exportedAtMillis", System.currentTimeMillis())
                .put("garments", garmentsJson)
                .put("calendarEntries", calendarJson)
                .put("outfits", outfitsJson)

            if (profile != null) {
                manifest.put(
                    "profile",
                    JSONObject()
                        .put("displayName", profile.displayName)
                        .put("email", profile.email ?: JSONObject.NULL)
                        .put("season", profile.season)
                        .put("silhouette", profile.silhouette)
                        .put("mannequinModel", profile.mannequinModel)
                        .put("city", profile.city)
                        .put("dailyReminderEnabled", profile.dailyReminderEnabled)
                        .put("dailyReminderHour", profile.dailyReminderHour)
                        .put("dailyReminderMinute", profile.dailyReminderMinute)
                        .put("fiberRestAlertsEnabled", profile.fiberRestAlertsEnabled)
                        .put("createdAtMillis", profile.createdAtMillis)
                        .put("updatedAtMillis", profile.updatedAtMillis)
                )
            }

            // Build ZIP into a temporary cache file first so destinationUri is never left half-written.
            val tempZip = File(context.cacheDir, "vestia_export_${UUID.randomUUID().toString().take(8)}.zip")
            try {
                ZipOutputStream(FileOutputStream(tempZip).buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry("manifest.json"))
                    zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    val buffer = ByteArray(16 * 1024)
                    filesToArchive.forEach { (entryName, file) ->
                        zip.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { fis ->
                            var read = fis.read(buffer)
                            while (read > 0) {
                                zip.write(buffer, 0, read)
                                read = fis.read(buffer)
                            }
                        }
                        zip.closeEntry()
                    }
                }

                val outStream = context.contentResolver.openOutputStream(destinationUri, "wt")
                    ?: context.contentResolver.openOutputStream(destinationUri)
                    ?: return@withContext Result.failure(IllegalStateException("Impossibile aprire il file di destinazione."))

                outStream.use { out ->
                    FileInputStream(tempZip).use { fis ->
                        fis.copyTo(out)
                    }
                }
            } finally {
                tempZip.delete()
            }

            Result.success(
                BackupSummary(
                    garmentCount = garments.size,
                    photoCount = filesToArchive.size,
                    calendarCount = calendarEntries.size,
                    outfitCount = outfits.size,
                    profileRestored = profile != null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(BACKUP_TAG, "Backup export failed", e)
            Result.failure(e)
        }
    }

    suspend fun importBackupZip(
        context: Context,
        sourceUri: Uri,
        userId: String,
        garmentDao: LocalGarmentDao,
        calendarDao: LocalCalendarDao,
        profileDao: LocalProfileDao? = null,
        outfitDao: LocalOutfitDao? = null
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "backup_stage_${UUID.randomUUID().toString().take(8)}")
        try {
            val inStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("Impossibile leggere l'archivio selezionato."))

            stagingDir.mkdirs()
            val canonicalStageRoot = stagingDir.canonicalPath + File.separator
            var manifestText: String? = null
            val stagedFiles = mutableMapOf<String, File>() // safeName -> staged file
            var totalBytesExtracted = 0L

            ZipInputStream(inStream.buffered()).use { zip ->
                var entriesProcessed = 0
                var entry = zip.nextEntry
                while (entry != null) {
                    entriesProcessed++
                    if (entriesProcessed > MAX_ZIP_ENTRIES) {
                        throw IllegalArgumentException("Archivio backup troppo grande.")
                    }
                    val entryName = entry.name
                    if (entryName.contains("..") || entryName.startsWith("/") || entryName.contains("\\")) {
                        throw SecurityException("Percorso non sicuro rilevato nell'archivio ZIP.")
                    }

                    if (!entry.isDirectory) {
                        when {
                            entryName == "manifest.json" -> {
                                val bytes = readBoundedBytes(
                                    zip = zip,
                                    maxBytes = MAX_MANIFEST_BYTES,
                                    remainingArchiveBytes = (MAX_TOTAL_ARCHIVE_BYTES - totalBytesExtracted)
                                )
                                totalBytesExtracted += bytes.size
                                manifestText = bytes.toString(Charsets.UTF_8)
                            }
                            entryName.startsWith("cutouts/") -> {
                                val rawFileName = entryName.removePrefix("cutouts/")
                                val safeName = sanitizeFilename(rawFileName)
                                if (safeName != null && isAllowedImageName(safeName) && !rawFileName.contains("/")) {
                                    val targetFile = File(stagingDir, safeName)
                                    if (!targetFile.canonicalPath.startsWith(canonicalStageRoot)) {
                                        throw SecurityException("Tentativo di scrittura fuori dalla directory consentita.")
                                    }
                                    val bytes = readBoundedBytes(
                                        zip = zip,
                                        maxBytes = MAX_SINGLE_FILE_BYTES,
                                        remainingArchiveBytes = (MAX_TOTAL_ARCHIVE_BYTES - totalBytesExtracted)
                                    )
                                    totalBytesExtracted += bytes.size
                                    FileOutputStream(targetFile).use { fos -> fos.write(bytes) }
                                    stagedFiles[safeName] = targetFile
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawManifest = manifestText
                ?: return@withContext Result.failure(IllegalArgumentException("File backup Vestia non valido (manifest.json mancante)."))

            val root = JSONObject(rawManifest)
            val garmentsJson = root.optJSONArray("garments") ?: JSONArray()
            val calendarJson = root.optJSONArray("calendarEntries") ?: JSONArray()
            val now = System.currentTimeMillis()

            // Validate & parse all records BEFORE promoting any file into filesDir/cutouts/
            val garmentLimit = minOf(garmentsJson.length(), MAX_GARMENT_RECORDS)
            val neededFileNames = mutableSetOf<String>()
            val parsedGarments = mutableListOf<Pair<JSONObject, String?>>()

            for (i in 0 until garmentLimit) {
                val obj = garmentsJson.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().take(64)
                val name = obj.optString("name").trim().take(100)
                if (id.isEmpty() || name.isEmpty()) continue
                val photoFileName = obj.optString("photoFileName", "")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let { sanitizeFilename(it) }
                    ?.takeIf { isAllowedImageName(it) && stagedFiles.containsKey(it) }
                if (photoFileName != null) neededFileNames.add(photoFileName)
                parsedGarments.add(obj to photoFileName)
            }

            // Promote validated cutout files from stagingDir to filesDir/cutouts/
            val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
            val canonicalCutoutsRoot = cutoutsDir.canonicalPath + File.separator
            val restoredFiles = mutableMapOf<String, String>()
            neededFileNames.forEach { safeName ->
                val src = stagedFiles[safeName] ?: return@forEach
                val dest = File(cutoutsDir, safeName)
                if (!dest.canonicalPath.startsWith(canonicalCutoutsRoot)) return@forEach
                src.copyTo(dest, overwrite = true)
                restoredFiles[safeName] = Uri.fromFile(dest).toString()
            }

            val entities = parsedGarments.map { (obj, safePhotoName) ->
                val id = obj.optString("id").trim().take(64)
                val name = obj.optString("name").trim().take(100)
                val rawHex = obj.optString("colorHex", "#111111").trim().uppercase()
                val validHex = if (HEX_COLOR_REGEX.matches(rawHex)) rawHex else "#111111"
                val category = GarmentCategory.fromRaw(obj.optString("category", "TOP")).name
                val season = GarmentSeason.fromRaw(obj.optString("season", "ALL_SEASON")).name

                LocalGarmentEntity(
                    id = id,
                    userId = userId,
                    name = name,
                    category = category,
                    subcategory = obj.optString("subcategory", "").trim().take(60),
                    fabric = obj.optString("fabric", "Cotone Egiziano").trim().ifBlank { "Cotone Egiziano" }.take(60),
                    brand = obj.optString("brand", "").trim().take(60),
                    colorHex = validHex,
                    colorName = obj.optString("colorName", "Neutro").trim().ifBlank { "Neutro" }.take(40),
                    season = season,
                    formality = obj.optInt("formality", 6).coerceIn(1, 10),
                    thermalWeight = obj.optInt("thermalWeight", 3).coerceIn(1, 5),
                    careGuide = obj.optString("careGuide", "").trim().take(300),
                    editorialNotes = obj.optString("editorialNotes", "").trim().take(400),
                    photoUri = safePhotoName?.let { restoredFiles[it] },
                    styleTagsCsv = obj.optString("styleTagsCsv", "").trim().take(240),
                    archived = obj.optBoolean("archived", false),
                    inLaundry = obj.optBoolean("inLaundry", false),
                    wearCount = obj.optInt("wearCount", 0).coerceIn(0, 10000),
                    lastWornAtMillis = readOptionalPositiveLong(obj, "lastWornAtMillis"),
                    createdAtMillis = readOptionalPositiveLong(obj, "createdAtMillis") ?: now,
                    updatedAtMillis = readOptionalPositiveLong(obj, "updatedAtMillis") ?: now
                )
            }

            if (entities.isNotEmpty()) {
                garmentDao.insertAll(entities)
            }

            val calendarLimit = minOf(calendarJson.length(), MAX_CALENDAR_RECORDS)
            val calendarEntities = mutableListOf<OutfitCalendarEntryEntity>()
            for (i in 0 until calendarLimit) {
                val obj = calendarJson.optJSONObject(i) ?: continue
                val dateIso = obj.optString("dateIso").trim().take(16)
                if (dateIso.isEmpty()) continue
                calendarEntities.add(
                    OutfitCalendarEntryEntity(
                        id = "${userId}_$dateIso",
                        userId = userId,
                        dateIso = dateIso,
                        title = obj.optString("title", "Look Atelier").trim().ifBlank { "Look Atelier" }.take(100),
                        outfitId = obj.optString("outfitId", "").trim().take(128).takeIf { it.isNotBlank() && it != "null" },
                        garmentIdsCsv = obj.optString("garmentIdsCsv", "").trim().take(650),
                        isPlanned = obj.optBoolean("isPlanned", false),
                        weatherNote = obj.optString("weatherNote", "").trim().take(120),
                        createdAtMillis = readOptionalPositiveLong(obj, "createdAtMillis") ?: now
                    )
                )
            }
            if (calendarEntities.isNotEmpty()) {
                calendarDao.insertAll(calendarEntities)
            }

            var restoredOutfitsCount = 0
            if (outfitDao != null) {
                val outfitsJson = root.optJSONArray("outfits") ?: JSONArray()
                val outfitLimit = minOf(outfitsJson.length(), MAX_OUTFIT_RECORDS)
                val outfitEntities = mutableListOf<LocalSavedOutfitEntity>()
                for (i in 0 until outfitLimit) {
                    val obj = outfitsJson.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().take(64)
                    val title = obj.optString("title").trim().ifBlank { "Look Atelier" }.take(100)
                    val garmentIdsCsv = obj.optString("garmentIdsCsv", "")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .take(10)
                        .joinToString(",")
                    if (id.isEmpty() || garmentIdsCsv.isEmpty()) continue
                    outfitEntities.add(
                        LocalSavedOutfitEntity(
                            id = id,
                            userId = userId,
                            title = title,
                            occasion = obj.optString("occasion", "Quotidiano Sartoriale").trim().ifBlank { "Quotidiano Sartoriale" }.take(60),
                            garmentIdsCsv = garmentIdsCsv,
                            harmonyScore = obj.optInt("harmonyScore", 88).coerceIn(0, 100),
                            harmonyType = obj.optString("harmonyType", "Neutro Architettonico").trim().ifBlank { "Neutro Architettonico" }.take(50),
                            weatherSummary = obj.optString("weatherSummary", "").trim().take(120),
                            stylistNote = obj.optString("stylistNote", "").trim().take(500),
                            wornCount = obj.optInt("wornCount", 0).coerceIn(0, 10_000),
                            createdAtMillis = readOptionalPositiveLong(obj, "createdAtMillis") ?: now,
                            updatedAtMillis = readOptionalPositiveLong(obj, "updatedAtMillis") ?: now
                        )
                    )
                }
                if (outfitEntities.isNotEmpty()) {
                    outfitDao.insertAll(outfitEntities)
                    restoredOutfitsCount = outfitEntities.size
                }
            }

            var profileRestored = false
            val profileObj = root.optJSONObject("profile")
            if (profileDao != null && profileObj != null) {
                val safeEmail = profileObj.optString("email", "")
                    .trim()
                    .take(120)
                    .takeIf { it.isNotBlank() && it != "null" }
                profileDao.upsertProfile(
                    LocalStyleProfileEntity(
                        userId = userId,
                        displayName = profileObj.optString("displayName", "Ospite Atelier").trim().ifBlank { "Ospite Atelier" }.take(80),
                        email = safeEmail,
                        season = ArmocromiaSeason.fromRaw(profileObj.optString("season", "UNIVERSAL")).name,
                        silhouette = BodySilhouette.fromRaw(profileObj.optString("silhouette", "TAILORED")).name,
                        mannequinModel = MannequinModel.fromRaw(profileObj.optString("mannequinModel", "FEMME")).name,
                        city = profileObj.optString("city", "Milano").trim().ifBlank { "Milano" }.take(80),
                        dailyReminderEnabled = profileObj.optBoolean("dailyReminderEnabled", true),
                        dailyReminderHour = profileObj.optInt("dailyReminderHour", 8).coerceIn(0, 23),
                        dailyReminderMinute = profileObj.optInt("dailyReminderMinute", 0).coerceIn(0, 59),
                        fiberRestAlertsEnabled = profileObj.optBoolean("fiberRestAlertsEnabled", true),
                        createdAtMillis = readOptionalPositiveLong(profileObj, "createdAtMillis") ?: now,
                        updatedAtMillis = readOptionalPositiveLong(profileObj, "updatedAtMillis") ?: now
                    )
                )
                profileRestored = true
            }

            Result.success(
                BackupSummary(
                    garmentCount = entities.size,
                    photoCount = restoredFiles.size,
                    calendarCount = calendarEntities.size,
                    outfitCount = restoredOutfitsCount,
                    profileRestored = profileRestored
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(BACKUP_TAG, "Backup import failed", e)
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun readOptionalPositiveLong(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key)
        return when (value) {
            is Number -> value.toLong().takeIf { it > 0L }
            is String -> value.toLongOrNull()?.takeIf { it > 0L }
            else -> null
        }
    }

    private fun readBoundedBytes(
        zip: ZipInputStream,
        maxBytes: Int,
        remainingArchiveBytes: Long
    ): ByteArray {
        val effectiveLimit = minOf(maxBytes.toLong(), remainingArchiveBytes)
        if (effectiveLimit <= 0L) {
            throw IllegalArgumentException("Limite complessivo archivio backup superato.")
        }
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        var read = zip.read(buf)
        while (read > 0) {
            total += read
            if (total > effectiveLimit) {
                throw IllegalArgumentException("File o archivio backup troppo grande.")
            }
            baos.write(buf, 0, read)
            read = zip.read(buf)
        }
        return baos.toByteArray()
    }

    internal fun sanitizeFilename(raw: String): String? {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "").take(80)
        if (cleaned.isEmpty() || cleaned == "." || cleaned == ".." || cleaned.startsWith(".")) {
            return null
        }
        return cleaned
    }

    internal fun isAllowedImageName(safeName: String): Boolean {
        val ext = safeName.substringAfterLast('.', "").lowercase()
        return ext in ALLOWED_IMAGE_EXTENSIONS
    }

    private fun uniqueImageFilename(
        rawName: String,
        garmentId: String,
        usedNames: Set<String>
    ): String? {
        val sanitized = sanitizeFilename(rawName)?.takeIf { isAllowedImageName(it) } ?: return null
        if (sanitized !in usedNames) return sanitized
        val ext = sanitized.substringAfterLast('.', "png")
        val base = sanitized.substringBeforeLast('.', sanitized).take(40)
        val suffix = garmentId.replace(Regex("[^A-Za-z0-9]"), "").take(12)
        val candidate = "${base}_$suffix.$ext".take(80)
        return candidate.takeIf { it !in usedNames }
    }
}
