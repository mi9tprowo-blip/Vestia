package com.example.domain

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.local.LocalCalendarDao
import com.example.data.local.LocalGarmentDao
import com.example.data.local.LocalGarmentEntity
import com.example.data.local.OutfitCalendarEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val BACKUP_TAG = "WardrobeBackupManager"
private const val MAX_ZIP_ENTRIES = 600
private const val MAX_SINGLE_FILE_BYTES = 12 * 1024 * 1024 // 12 MB safety cap

data class BackupSummary(
    val garmentCount: Int,
    val photoCount: Int,
    val calendarCount: Int
)

/**
 * Zero-permission Storage Access Framework (SAF) ZIP Backup & Restore manager.
 * Packages all local Room garments, outfit calendar history, and local cutout PNG/JPG files
 * into a single portable `.zip` archive the user can save to Google Drive, Downloads, or Files.
 */
object WardrobeBackupManager {

    suspend fun exportBackupZip(
        context: Context,
        destinationUri: Uri,
        userId: String,
        garmentDao: LocalGarmentDao,
        calendarDao: LocalCalendarDao
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val garments = garmentDao.getGarmentsForUserOnce(userId)
            val calendarEntries = calendarDao.getEntriesForUserOnce(userId)

            val garmentsJson = JSONArray()
            val filesToArchive = linkedMapOf<String, File>()

            garments.forEach { g ->
                var archivedImageName: String? = null
                val rawUri = g.photoUri
                if (!rawUri.isNullOrBlank()) {
                    val parsed = Uri.parse(rawUri)
                    if (parsed.scheme == "file" && parsed.path != null) {
                        val file = File(parsed.path!!)
                        if (file.exists() && file.isFile && file.length() <= MAX_SINGLE_FILE_BYTES) {
                            val safeName = sanitizeFilename(file.name)
                            if (safeName.isNotEmpty()) {
                                archivedImageName = safeName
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

            val manifest = JSONObject()
                .put("schemaVersion", 2)
                .put("exportedAtMillis", System.currentTimeMillis())
                .put("garments", garmentsJson)
                .put("calendarEntries", calendarJson)

            val outStream = context.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(IllegalStateException("Impossibile aprire il file di destinazione."))

            ZipOutputStream(outStream.buffered()).use { zip ->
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

            Result.success(
                BackupSummary(
                    garmentCount = garments.size,
                    photoCount = filesToArchive.size,
                    calendarCount = calendarEntries.size
                )
            )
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
        calendarDao: LocalCalendarDao
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        try {
            val inStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("Impossibile leggere l'archivio selezionato."))

            val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
            val canonicalCutoutsRoot = cutoutsDir.canonicalPath + File.separator
            var manifestText: String? = null
            val restoredFiles = mutableMapOf<String, String>() // filename -> file:// URI

            ZipInputStream(inStream.buffered()).use { zip ->
                var entriesProcessed = 0
                var entry = zip.nextEntry
                while (entry != null) {
                    entriesProcessed++
                    if (entriesProcessed > MAX_ZIP_ENTRIES) {
                        throw IllegalArgumentException("Archivio backup troppo grande.")
                    }
                    val entryName = entry.name
                    // Strict Zip Slip traversal protection
                    if (entryName.contains("..") || entryName.startsWith("/") || entryName.contains("\\")) {
                        throw SecurityException("Percorso non sicuro rilevato nell'archivio ZIP.")
                    }

                    if (!entry.isDirectory) {
                        when {
                            entryName == "manifest.json" -> {
                                manifestText = readBoundedBytes(zip, MAX_SINGLE_FILE_BYTES)
                                    .toString(Charsets.UTF_8)
                            }
                            entryName.startsWith("cutouts/") -> {
                                val rawFileName = entryName.removePrefix("cutouts/")
                                val safeName = sanitizeFilename(rawFileName)
                                if (safeName.isNotEmpty() && !safeName.contains("/")) {
                                    val targetFile = File(cutoutsDir, safeName)
                                    if (!targetFile.canonicalPath.startsWith(canonicalCutoutsRoot)) {
                                        throw SecurityException("Tentativo di scrittura fuori dalla directory consentita.")
                                    }
                                    val bytes = readBoundedBytes(zip, MAX_SINGLE_FILE_BYTES)
                                    FileOutputStream(targetFile).use { fos -> fos.write(bytes) }
                                    restoredFiles[safeName] = Uri.fromFile(targetFile).toString()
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
            val entities = mutableListOf<LocalGarmentEntity>()
            val now = System.currentTimeMillis()

            for (i in 0 until garmentsJson.length()) {
                val obj = garmentsJson.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().take(64)
                val name = obj.optString("name").trim().take(100)
                if (id.isEmpty() || name.isEmpty()) continue

                val photoFileName = obj.optString("photoFileName", "").takeIf { it.isNotBlank() && it != "null" }
                val restoredUri = photoFileName?.let { restoredFiles[sanitizeFilename(it)] }

                entities.add(
                    LocalGarmentEntity(
                        id = id,
                        userId = userId,
                        name = name,
                        category = obj.optString("category", "TOP"),
                        subcategory = obj.optString("subcategory", ""),
                        fabric = obj.optString("fabric", "Cotone Egiziano"),
                        brand = obj.optString("brand", ""),
                        colorHex = obj.optString("colorHex", "#111111"),
                        colorName = obj.optString("colorName", "Neutro"),
                        season = obj.optString("season", "ALL_SEASON"),
                        formality = obj.optInt("formality", 6).coerceIn(1, 10),
                        thermalWeight = obj.optInt("thermalWeight", 3).coerceIn(1, 5),
                        careGuide = obj.optString("careGuide", ""),
                        editorialNotes = obj.optString("editorialNotes", ""),
                        photoUri = restoredUri,
                        styleTagsCsv = obj.optString("styleTagsCsv", ""),
                        archived = obj.optBoolean("archived", false),
                        inLaundry = obj.optBoolean("inLaundry", false),
                        wearCount = obj.optInt("wearCount", 0).coerceAtLeast(0),
                        lastWornAtMillis = if (obj.isNull("lastWornAtMillis")) null else obj.optLong("lastWornAtMillis"),
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now)
                    )
                )
            }

            if (entities.isNotEmpty()) {
                garmentDao.insertAll(entities)
            }

            val calendarJson = root.optJSONArray("calendarEntries") ?: JSONArray()
            val calendarEntities = mutableListOf<OutfitCalendarEntryEntity>()
            for (i in 0 until calendarJson.length()) {
                val obj = calendarJson.optJSONObject(i) ?: continue
                val dateIso = obj.optString("dateIso").trim().take(16)
                if (dateIso.isEmpty()) continue
                calendarEntities.add(
                    OutfitCalendarEntryEntity(
                        id = "${userId}_$dateIso",
                        userId = userId,
                        dateIso = dateIso,
                        title = obj.optString("title", "Look Atelier").take(100),
                        outfitId = obj.optString("outfitId", "").takeIf { it.isNotBlank() && it != "null" },
                        garmentIdsCsv = obj.optString("garmentIdsCsv", ""),
                        isPlanned = obj.optBoolean("isPlanned", false),
                        weatherNote = obj.optString("weatherNote", "").take(120),
                        createdAtMillis = obj.optLong("createdAtMillis", now)
                    )
                )
            }
            if (calendarEntities.isNotEmpty()) {
                calendarDao.insertAll(calendarEntities)
            }

            Result.success(
                BackupSummary(
                    garmentCount = entities.size,
                    photoCount = restoredFiles.size,
                    calendarCount = calendarEntities.size
                )
            )
        } catch (e: Exception) {
            Log.e(BACKUP_TAG, "Backup import failed", e)
            Result.failure(e)
        }
    }

    private fun readBoundedBytes(zip: ZipInputStream, maxBytes: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        var read = zip.read(buf)
        while (read > 0) {
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("File singolo troppo grande nell'archivio backup.")
            }
            baos.write(buf, 0, read)
            read = zip.read(buf)
        }
        return baos.toByteArray()
    }

    private fun sanitizeFilename(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9._-]"), "").take(80)
    }
}
