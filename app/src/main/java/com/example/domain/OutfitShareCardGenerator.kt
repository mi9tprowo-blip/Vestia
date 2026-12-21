package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.Garment
import com.example.model.GarmentCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private const val SHARE_TAG = "OutfitShareCard"

/**
 * Renders a refined 1080x1350 Quiet Luxury editorial Look Card PNG for an outfit
 * and opens Android's native Share Sheet via FileProvider (zero storage permissions).
 */
object OutfitShareCardGenerator {

    suspend fun shareOutfitLookCard(
        context: Context,
        title: String,
        occasion: String,
        harmonyScore: Int,
        harmonyType: String,
        garments: List<Garment>
    ): Result<Unit> {
        val cardResult = withContext(Dispatchers.IO) {
            var bmp: Bitmap? = null
            try {
                bmp = renderLookCardBitmap(
                    title = title.ifBlank { "Composizione Atelier" },
                    occasion = occasion.ifBlank { "Quotidiano Sartoriale" },
                    harmonyScore = harmonyScore,
                    harmonyType = harmonyType,
                    garments = garments.take(6)
                )
                val shareDir = File(context.cacheDir, "shared_looks").apply { mkdirs() }
                shareDir.listFiles()?.forEach { it.delete() }
                val outFile = File(shareDir, "vestia_look_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                Result.success(outFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(SHARE_TAG, "Failed generating shareable look card", e)
                Result.failure(e)
            } finally {
                if (bmp != null && !bmp.isRecycled) bmp.recycle()
            }
        }

        val cardFile = cardResult.getOrElse { err ->
            return Result.failure(err)
        }

        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cardFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Vestia Atelier — $title ($occasion) • Armonia $harmonyScore%"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Condividi Look Vestia").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SHARE_TAG, "Unable to launch Android share sheet", e)
            Result.failure(e)
        }
    }

    private fun renderLookCardBitmap(
        title: String,
        occasion: String,
        harmonyScore: Int,
        harmonyType: String,
        garments: List<Garment>
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        canvas.drawColor(Color.parseColor("#F5F1E8"))

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#D8C7A8")
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 18f, 18f, framePaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A6B3D")
            textSize = 26f
            letterSpacing = 0.28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        canvas.drawText("VESTIA ATELIER • LOOKBOOK", 84f, 118f, brandPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1918")
            textSize = 52f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val ellipsizedTitle = ellipsize(title, titlePaint, width - 168f)
        canvas.drawText(ellipsizedTitle, 84f, 186f, titlePaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B645C")
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerSub = ellipsize(
            "${occasion.uppercase()}  •  ARMONIA $harmonyScore% ($harmonyType)",
            subPaint,
            width - 168f
        )
        canvas.drawText(headerSub, 84f, 234f, subPaint)

        canvas.drawLine(84f, 266f, width - 84f, 266f, framePaint)

        val cols = 2
        val gap = 28f
        val gridLeft = 84f
        val gridTop = 300f
        val cellW = (width - gridLeft * 2f - gap) / cols
        val rows = ((garments.size + 1) / 2).coerceIn(1, 3)
        val availableH = height - gridTop - 160f
        val cellH = ((availableH - gap * (rows - 1)) / rows).coerceAtMost(310f)

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#FFFFFF")
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A6B3D")
            textSize = 20f
            letterSpacing = 0.12f
        }
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1918")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val fabricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B645C")
            textSize = 21f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val colorLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B645C")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bitmapFilterPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        garments.forEachIndexed { idx, garment ->
            val col = idx % cols
            val row = idx / cols
            val left = gridLeft + col * (cellW + gap)
            val top = gridTop + row * (cellH + gap)
            val rect = RectF(left, top, left + cellW, top + cellH)

            canvas.drawRoundRect(rect, 12f, 12f, cardBgPaint)
            canvas.drawRoundRect(rect, 12f, 12f, framePaint)

            val visualRect = RectF(left + 18f, top + 18f, left + 168f, top + cellH - 18f)
            val photoBmp = loadLocalGarmentBitmap(garment.photoUri, targetSize = 320)
            if (photoBmp != null) {
                try {
                    val scale = min(
                        visualRect.width() / photoBmp.width.toFloat(),
                        visualRect.height() / photoBmp.height.toFloat()
                    )
                    val dw = photoBmp.width * scale
                    val dh = photoBmp.height * scale
                    val dx = visualRect.centerX() - dw / 2f
                    val dy = visualRect.centerY() - dh / 2f
                    canvas.drawBitmap(
                        photoBmp,
                        null,
                        RectF(dx, dy, dx + dw, dy + dh),
                        bitmapFilterPaint
                    )
                } finally {
                    if (!photoBmp.isRecycled) photoBmp.recycle()
                }
            } else {
                val swatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = parseSafeColor(garment.colorHex)
                }
                canvas.drawCircle(visualRect.centerX(), visualRect.centerY(), 52f, swatchPaint)
                canvas.drawCircle(visualRect.centerX(), visualRect.centerY(), 52f, framePaint)
            }

            val textX = left + 186f
            val maxTextW = (left + cellW - textX - 18f).coerceAtLeast(60f)
            val catLabel = GarmentCategory.fromRaw(garment.category).labelIt.uppercase()
            canvas.drawText(ellipsize(catLabel, labelPaint, maxTextW), textX, top + 68f, labelPaint)
            canvas.drawText(ellipsize(garment.name, namePaint, maxTextW), textX, top + 108f, namePaint)
            canvas.drawText(ellipsize(garment.fabric, fabricPaint, maxTextW), textX, top + 144f, fabricPaint)
            canvas.drawText(ellipsize(garment.colorName, colorLabelPaint, maxTextW), textX, top + 180f, colorLabelPaint)
        }

        val footerY = height - 96f
        val paletteLabel = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A6B3D")
            textSize = 22f
            letterSpacing = 0.16f
        }
        canvas.drawText("PALETTE CROMATICA", 84f, footerY + 8f, paletteLabel)
        garments.forEachIndexed { i, g ->
            val cx = 420f + i * 54f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = parseSafeColor(g.colorHex)
            }
            canvas.drawCircle(cx, footerY, 18f, dotPaint)
            canvas.drawCircle(cx, footerY, 18f, framePaint)
        }

        return bmp
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String =
        TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()

    private fun loadLocalGarmentBitmap(photoUri: String?, targetSize: Int): Bitmap? {
        if (photoUri.isNullOrBlank()) return null
        return try {
            val parsed = Uri.parse(photoUri)
            if (parsed.scheme == "file" && parsed.path != null) {
                val f = File(parsed.path!!)
                if (f.exists()) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                    var sample = 1
                    val longest = max(bounds.outWidth, bounds.outHeight)
                    while ((longest / sample) > targetSize * 2) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                } else null
            } else null
        } catch (e: Exception) {
            Log.w(SHARE_TAG, "Unable to decode garment photo for share card: $photoUri", e)
            null
        }
    }

    private fun parseSafeColor(hex: String): Int = try {
        Color.parseColor(hex.trim())
    } catch (_: Exception) {
        Color.parseColor("#8A7E72")
    }
}
