package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.NormalizedCropBox
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

private const val CUTOUT_TAG = "GarmentCutoutEngine"
private const val MAX_DIMENSION_PX = 1024
private const val MLKIT_TIMEOUT_MS = 25_000L
private const val STALE_CAPTURE_MAX_AGE_MS = 24L * 3_600_000L
private const val USER_BODY_FILENAME = "user_silhouette_stage.jpg"

data class GarmentCutoutResult(
    val cutoutUri: Uri,
    val originalUri: Uri,
    val wasCutOut: Boolean,
    val statusNote: String
)

/**
 * Free, 100% on-device garment background removal powered by Google ML Kit Subject Segmentation.
 * Persists transparent PNG cutouts in app-private storage so Coil can render them reliably
 * across restarts in the Wardrobe, Mannequin Stage, and Interactive Flat-Lay.
 */
object GarmentCutoutEngine {

    private val segmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        SubjectSegmentation.getClient(options)
    }

    /**
     * Decodes a gallery/file URI into a mutable software ARGB_8888 Bitmap safe for ML Kit and pixel trimming.
     * Always handles downsampling and EXIF orientation safely (including API 24-27).
     */
    suspend fun decodeSoftwareBitmapAsync(
        context: Context,
        uri: Uri,
        maxSide: Int = MAX_DIMENSION_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        decodeSoftwareBitmap(context, uri, maxSide)
    }

    fun decodeSoftwareBitmap(
        context: Context,
        uri: Uri,
        maxSide: Int = MAX_DIMENSION_PX
    ): Bitmap? {
        return try {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxSide) {
                        val scale = maxSide.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                decodeSampledLegacy(context, uri, maxSide) ?: return null
            }
            val normalized = normalizeBitmap(raw, maxSide)
            if (normalized !== raw && !raw.isRecycled) {
                raw.recycle()
            }
            normalized
        } catch (e: Exception) {
            Log.e(CUTOUT_TAG, "Failed to decode URI into bitmap", e)
            null
        }
    }

    private fun decodeSampledLegacy(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
        while ((longest / sampleSize) > maxSide * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            try {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
        } ?: ExifInterface.ORIENTATION_NORMAL

        return applyExifOrientation(decoded, orientation)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return rotated
    }

    /**
     * Runs ML Kit Subject Segmentation on-device, trims transparent borders around the garment,
     * and persists both the transparent cutout PNG and the normalized original copy locally.
     */
    suspend fun extractGarmentCutout(
        context: Context,
        sourceBitmap: Bitmap
    ): GarmentCutoutResult = withContext(Dispatchers.Default) {
        val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
        val token = UUID.randomUUID().toString().take(12)
        val normalized = normalizeBitmap(sourceBitmap)
        val ownsNormalized = normalized !== sourceBitmap

        val origFile = File(cutoutsDir, "orig_$token.jpg")
        withContext(Dispatchers.IO) {
            FileOutputStream(origFile).use { out ->
                normalized.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
        val originalUri = Uri.fromFile(origFile)

        try {
            val inputImage = InputImage.fromBitmap(normalized, 0)
            val result = withTimeout(MLKIT_TIMEOUT_MS) {
                segmenter.process(inputImage).await()
            }
            val foreground = result.foregroundBitmap

            if (foreground != null) {
                val trimmed = try {
                    trimTransparentBounds(foreground, paddingPx = 6)
                } finally {
                    // Recycle foreground only if trim returns null or creates a new bitmap copy later
                }
                if (trimmed != null) {
                    if (trimmed !== foreground && !foreground.isRecycled) {
                        foreground.recycle()
                    }
                    try {
                        val cutoutFile = File(cutoutsDir, "cutout_$token.png")
                        withContext(Dispatchers.IO) {
                            FileOutputStream(cutoutFile).use { out ->
                                trimmed.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                        }
                        return@withContext GarmentCutoutResult(
                            cutoutUri = Uri.fromFile(cutoutFile),
                            originalUri = originalUri,
                            wasCutOut = true,
                            statusNote = "Sfondo rimosso automaticamente con ML Kit on-device."
                        )
                    } finally {
                        if (!trimmed.isRecycled) trimmed.recycle()
                    }
                } else if (!foreground.isRecycled) {
                    foreground.recycle()
                }
            }

            GarmentCutoutResult(
                cutoutUri = originalUri,
                originalUri = originalUri,
                wasCutOut = false,
                statusNote = "Soggetto non separabile nettamente: foto salvata intera."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(CUTOUT_TAG, "ML Kit subject segmentation unavailable or timed out; using original", e)
            GarmentCutoutResult(
                cutoutUri = originalUri,
                originalUri = originalUri,
                wasCutOut = false,
                statusNote = "Ritaglio automatico non disponibile al momento: foto salvata intera."
            )
        } finally {
            if (ownsNormalized && !normalized.isRecycled) {
                normalized.recycle()
            }
        }
    }

    /**
     * Two-tier helper for partial, closeup, or worn/multi-item garment photos:
     * 1) Crops the source bitmap using the AI-suggested normalized bounding box (if valid).
     * 2) Saves a clean cropped card JPEG (never mangled by forced segmentation on worn/partial shots).
     * 3) Optionally runs ML Kit on-device cutout on the cropped region when requested.
     */
    suspend fun cropAndExtractGarment(
        context: Context,
        sourceBitmap: Bitmap,
        cropBox: NormalizedCropBox?,
        runCutoutOnCrop: Boolean = false
    ): GarmentCutoutResult = withContext(Dispatchers.Default) {
        val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
        val token = UUID.randomUUID().toString().take(12)
        val normalized = normalizeBitmap(sourceBitmap)
        val ownsNormalized = normalized !== sourceBitmap

        val bounds = cropBox
            ?.takeUnless { it.isNearlyFullFrame() }
            ?.toPixelBounds(normalized.width, normalized.height, paddingFraction = 0.04f)
        val cropped = if (bounds != null) {
            Bitmap.createBitmap(normalized, bounds.left, bounds.top, bounds.width, bounds.height)
        } else {
            normalized
        }
        val ownsCropped = cropped !== normalized

        val cropFile = File(cutoutsDir, "crop_$token.jpg")
        withContext(Dispatchers.IO) {
            FileOutputStream(cropFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
        val cropUri = Uri.fromFile(cropFile)

        try {
            if (!runCutoutOnCrop) {
                val note = if (bounds != null) {
                    "Card ritagliata sull'area del capo rilevato."
                } else {
                    "Foto salvata intera senza scontorno forzato."
                }
                return@withContext GarmentCutoutResult(
                    cutoutUri = cropUri,
                    originalUri = cropUri,
                    wasCutOut = false,
                    statusNote = note
                )
            }

            val inputImage = InputImage.fromBitmap(cropped, 0)
            val result = withTimeout(MLKIT_TIMEOUT_MS) {
                segmenter.process(inputImage).await()
            }
            val foreground = result.foregroundBitmap
            if (foreground != null) {
                val trimmed = trimTransparentBounds(foreground, paddingPx = 6)
                if (trimmed != null) {
                    if (trimmed !== foreground && !foreground.isRecycled) {
                        foreground.recycle()
                    }
                    try {
                        val cutoutFile = File(cutoutsDir, "cutout_$token.png")
                        withContext(Dispatchers.IO) {
                            FileOutputStream(cutoutFile).use { out ->
                                trimmed.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                        }
                        return@withContext GarmentCutoutResult(
                            cutoutUri = Uri.fromFile(cutoutFile),
                            originalUri = cropUri,
                            wasCutOut = true,
                            statusNote = if (bounds != null) {
                                "Capo ritagliato e scontornato con ML Kit."
                            } else {
                                "Sfondo rimosso automaticamente con ML Kit on-device."
                            }
                        )
                    } finally {
                        if (!trimmed.isRecycled) trimmed.recycle()
                    }
                } else if (!foreground.isRecycled) {
                    foreground.recycle()
                }
            }

            GarmentCutoutResult(
                cutoutUri = cropUri,
                originalUri = cropUri,
                wasCutOut = false,
                statusNote = if (bounds != null) {
                    "Area del capo salvata come card pulita."
                } else {
                    "Soggetto non separabile nettamente: foto salvata intera."
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(CUTOUT_TAG, "Cropped ML Kit segmentation unavailable; keeping clean crop card", e)
            GarmentCutoutResult(
                cutoutUri = cropUri,
                originalUri = cropUri,
                wasCutOut = false,
                statusNote = if (bounds != null) {
                    "Area del capo salvata come card ritagliata."
                } else {
                    "Ritaglio automatico non disponibile: foto salvata intera."
                }
            )
        } finally {
            if (ownsCropped && !cropped.isRecycled) cropped.recycle()
            if (ownsNormalized && !normalized.isRecycled) normalized.recycle()
        }
    }

    /**
     * Persists a manually refined transparent cutout Bitmap (after touch-eraser touch-up)
     * as a fresh PNG in app-private storage so Coil and Filament reload it cleanly.
     */
    suspend fun saveEditedCutoutBitmap(
        context: Context,
        editedBitmap: Bitmap
    ): Uri {
        val trimmed = withContext(Dispatchers.Default) {
            trimTransparentBounds(editedBitmap, paddingPx = 6) ?: editedBitmap
        }
        val ownsTrimmed = trimmed !== editedBitmap
        return withContext(Dispatchers.IO) {
            try {
                val cutoutsDir = File(context.filesDir, "cutouts").apply { mkdirs() }
                val token = UUID.randomUUID().toString().take(12)
                val outFile = File(cutoutsDir, "cutout_edit_$token.png")
                FileOutputStream(outFile).use { out ->
                    trimmed.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Uri.fromFile(outFile)
            } finally {
                if (ownsTrimmed && !trimmed.isRecycled) {
                    trimmed.recycle()
                }
            }
        }
    }

    /**
     * Persists an optional user full-body photo locally for real garment try-on in the Fitting Room.
     */
    suspend fun saveUserBodyPhoto(context: Context, sourceBitmap: Bitmap): Uri =
        withContext(Dispatchers.IO) {
            val atelierDir = File(context.filesDir, "atelier").apply { mkdirs() }
            val normalized = normalizeBitmap(sourceBitmap, maxSide = 1280)
            val ownsNormalized = normalized !== sourceBitmap
            try {
                atelierDir.listFiles { f -> f.name.startsWith("body_") }?.forEach { it.delete() }
                val outFile = File(atelierDir, "body_${System.currentTimeMillis()}_$USER_BODY_FILENAME")
                FileOutputStream(outFile).use { out ->
                    normalized.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                Uri.fromFile(outFile)
            } finally {
                if (ownsNormalized && !normalized.isRecycled) {
                    normalized.recycle()
                }
            }
        }

    suspend fun getSavedUserBodyPhotoUriAsync(context: Context): String? = withContext(Dispatchers.IO) {
        getSavedUserBodyPhotoUri(context)
    }

    fun getSavedUserBodyPhotoUri(context: Context): String? {
        val atelierDir = File(context.filesDir, "atelier")
        if (!atelierDir.exists()) return null
        val file = atelierDir.listFiles { f -> f.name.endsWith(USER_BODY_FILENAME) }
            ?.maxByOrNull { it.lastModified() }
        return file?.let { Uri.fromFile(it).toString() }
    }

    fun clearUserBodyPhoto(context: Context) {
        val atelierDir = File(context.filesDir, "atelier")
        atelierDir.listFiles { f -> f.name.endsWith(USER_BODY_FILENAME) }?.forEach { it.delete() }
    }

    /**
     * Creates a temporary FileProvider URI for zero-permission system camera capture
     * via ActivityResultContracts.TakePicture() and prunes stale captures older than 24h.
     */
    fun createCameraCaptureUri(context: Context): Uri {
        val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        cleanupStaleCameraCaptures(captureDir)
        val file = File(captureDir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun cleanupStaleCameraCaptures(captureDir: File) {
        val cutoff = System.currentTimeMillis() - STALE_CAPTURE_MAX_AGE_MS
        captureDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    /**
     * Deletes locally persisted cutout/original image files when a garment is removed,
     * including manually edited variants (`cutout_edit_<token>.png`).
     */
    fun deleteCutoutFiles(photoUri: String?) {
        if (photoUri.isNullOrBlank()) return
        try {
            val parsed = Uri.parse(photoUri)
            if (parsed.scheme == "file") {
                val file = parsed.path?.let { File(it) } ?: return
                if (file.exists()) file.delete()
                val parent = file.parentFile ?: return
                val token = extractCutoutToken(file.name)
                if (token.isNotBlank()) {
                    File(parent, "cutout_$token.png").takeIf { it.exists() }?.delete()
                    File(parent, "cutout_edit_$token.png").takeIf { it.exists() }?.delete()
                    File(parent, "orig_$token.jpg").takeIf { it.exists() }?.delete()
                    File(parent, "crop_$token.jpg").takeIf { it.exists() }?.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(CUTOUT_TAG, "Unable to delete local cutout file for $photoUri", e)
        }
    }

    internal fun extractCutoutToken(fileName: String): String {
        return fileName
            .removePrefix("cutout_edit_")
            .removePrefix("cutout_")
            .removePrefix("orig_")
            .removePrefix("crop_")
            .substringBefore(".")
    }

    private fun normalizeBitmap(source: Bitmap, maxSide: Int = MAX_DIMENSION_PX): Bitmap {
        val software = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            source
        }
        val longest = max(software.width, software.height)
        if (longest <= maxSide) return software
        val scale = maxSide.toFloat() / longest.toFloat()
        val targetW = (software.width * scale).toInt().coerceAtLeast(1)
        val targetH = (software.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(software, targetW, targetH, true)
        if (software !== source && software !== scaled && !software.isRecycled) {
            software.recycle()
        }
        return scaled
    }

    /**
     * Crops away empty transparent margins around a segmented garment so it fills studio stages cleanly.
     * Returns null if fewer than 1% of pixels are visible (segmentation found no foreground).
     */
    private fun trimTransparentBounds(bitmap: Bitmap, paddingPx: Int): Bitmap? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        var visibleCount = 0

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha > 24) {
                    visibleCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val totalPixels = width * height
        if (maxX < minX || maxY < minY || visibleCount < (totalPixels * 0.01f)) {
            return null
        }

        val left = max(0, minX - paddingPx)
        val top = max(0, minY - paddingPx)
        val right = min(width - 1, maxX + paddingPx)
        val bottom = min(height - 1, maxY + paddingPx)
        val cropW = (right - left + 1).coerceAtLeast(1)
        val cropH = (bottom - top + 1).coerceAtLeast(1)

        return Bitmap.createBitmap(bitmap, left, top, cropW, cropH)
    }
}
