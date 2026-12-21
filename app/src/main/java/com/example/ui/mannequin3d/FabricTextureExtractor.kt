package com.example.ui.mannequin3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

private const val TEXTURE_TAG = "FabricTextureExtractor"
private const val TARGET_TEXTURE_SIZE = 256

/**
 * Extracts a clean, opaque, seamless 256x256 fabric texture swatch from a real garment photo
 * (including transparent ML Kit cutout PNGs) so it maps naturally onto 3D garment meshes
 * without showing transparent holes, hangers, or background artifacts.
 */
object FabricTextureExtractor {

    // 8 MB byte-sized cache (each 256x256 ARGB_8888 swatch is ~256 KB)
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    suspend fun extractFabricTexture(
        context: Context,
        photoUri: String
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (photoUri.isBlank()) return@withContext null
        cache.get(photoUri)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        val source = decodeCompactBitmap(context, photoUri) ?: return@withContext null
        try {
            val swatch = buildOpaqueFabricSwatch(source)
            if (swatch != null) {
                cache.put(photoUri, swatch)
            }
            swatch
        } catch (e: Exception) {
            Log.w(TEXTURE_TAG, "Failed extracting fabric texture from $photoUri", e)
            null
        } finally {
            if (!source.isRecycled) source.recycle()
        }
    }

    private fun decodeCompactBitmap(context: Context, photoUri: String): Bitmap? {
        return try {
            val parsed = Uri.parse(photoUri)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (parsed.scheme == "file" && parsed.path != null) {
                val file = File(parsed.path!!)
                if (!file.exists()) return null
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
                val sample = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, TARGET_TEXTURE_SIZE)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            } else {
                context.contentResolver.openInputStream(parsed)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
                val sample = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, TARGET_TEXTURE_SIZE)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(parsed)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
        } catch (e: Exception) {
            Log.w(TEXTURE_TAG, "Unable to decode $photoUri", e)
            null
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while (width / sample > maxDim * 2 || height / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    /**
     * Locates the core opaque garment region (ignoring transparent cutout margins),
     * samples the interior 58% fabric area (capturing real weave, stripes, patterns, and hue),
     * fills any sparse transparent pixels with the garment's median fabric color,
     * and mirrors it cleanly into a seamless 256x256 3D texture map.
     */
    private fun buildOpaqueFabricSwatch(src: Bitmap): Bitmap? {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return null

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var opaqueCount = 0

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val px = pixels[row + x]
                val a = (px ushr 24) and 0xFF
                if (a > 180) {
                    opaqueCount++
                    sumR += (px ushr 16) and 0xFF
                    sumG += (px ushr 8) and 0xFF
                    sumB += px and 0xFF
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (opaqueCount < 32 || maxX <= minX || maxY <= minY) return null

        val avgR = (sumR / opaqueCount).toInt().coerceIn(0, 255)
        val avgG = (sumG / opaqueCount).toInt().coerceIn(0, 255)
        val avgB = (sumB / opaqueCount).toInt().coerceIn(0, 255)
        val avgColor = (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB

        // Take the core interior torso/fabric rectangle to avoid outer cutout edges or neckline holes
        val boxW = maxX - minX + 1
        val boxH = maxY - minY + 1
        val insetX = (boxW * 0.22f).toInt()
        val insetY = (boxH * 0.22f).toInt()
        val cropLeft = (minX + insetX).coerceIn(0, w - 2)
        val cropTop = (minY + insetY).coerceIn(0, h - 2)
        val cropRight = max(cropLeft + 2, min(w - 1, maxX - insetX))
        val cropBottom = max(cropTop + 2, min(h - 1, maxY - insetY))
        val cropW = (cropRight - cropLeft + 1).coerceAtLeast(2)
        val cropH = (cropBottom - cropTop + 1).coerceAtLeast(2)

        // Build clean opaque patch replacing any transparent pixels with average fabric color
        val cleanCrop = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
        val cropPixels = IntArray(cropW * cropH)
        for (y in 0 until cropH) {
            val srcRow = (cropTop + y) * w + cropLeft
            val dstRow = y * cropW
            for (x in 0 until cropW) {
                val px = pixels[srcRow + x]
                val a = (px ushr 24) and 0xFF
                cropPixels[dstRow + x] = if (a > 200) {
                    (0xFF shl 24) or (px and 0x00FFFFFF)
                } else {
                    avgColor
                }
            }
        }
        cleanCrop.setPixels(cropPixels, 0, cropW, 0, 0, cropW, cropH)

        // Compose a 2x2 mirrored tile at 256x256 so the 3D UV wrap around the mannequin has ZERO visible seam!
        val half = TARGET_TEXTURE_SIZE / 2
        val quadrant = Bitmap.createScaledBitmap(cleanCrop, half, half, true)
        cleanCrop.recycle()

        val output = Bitmap.createBitmap(TARGET_TEXTURE_SIZE, TARGET_TEXTURE_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        // Top-Left (normal)
        canvas.drawBitmap(quadrant, 0f, 0f, paint)
        // Top-Right (mirrored X)
        val flipX = Matrix().apply {
            setScale(-1f, 1f)
            postTranslate(TARGET_TEXTURE_SIZE.toFloat(), 0f)
        }
        canvas.drawBitmap(quadrant, flipX, paint)
        // Bottom-Left (mirrored Y)
        val flipY = Matrix().apply {
            setScale(1f, -1f)
            postTranslate(0f, TARGET_TEXTURE_SIZE.toFloat())
        }
        canvas.drawBitmap(quadrant, flipY, paint)
        // Bottom-Right (mirrored XY)
        val flipXY = Matrix().apply {
            setScale(-1f, -1f)
            postTranslate(TARGET_TEXTURE_SIZE.toFloat(), TARGET_TEXTURE_SIZE.toFloat())
        }
        canvas.drawBitmap(quadrant, flipXY, paint)

        quadrant.recycle()
        return output
    }
}
