package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

private data class EraseStroke(
    val points: List<Pair<Float, Float>>, // normalized bitmap pixel coordinates
    val radiusPx: Float
)

/**
 * Full-screen interactive touch eraser to clean up any residual hanger, shadow, or background edge
 * left by automatic ML Kit cutout segmentation. Supports Undo and adjustable brush sizes.
 */
@Composable
fun CutoutEraserDialog(
    photoUri: String,
    garmentName: String,
    onDismiss: () -> Unit,
    onSaveEditedBitmap: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var brushRadiusBitmapPx by remember { mutableFloatStateOf(28f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val strokes = remember { mutableStateListOf<EraseStroke>() }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    LaunchedEffect(photoUri) {
        val loaded = withContext(Dispatchers.IO) {
            try {
                val parsed = Uri.parse(photoUri)
                val decoded = if (parsed.scheme == "file" && parsed.path != null) {
                    val f = File(parsed.path!!)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                } else {
                    context.contentResolver.openInputStream(parsed)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                decoded?.copy(Bitmap.Config.ARGB_8888, true)
            } catch (_: Exception) {
                null
            }
        }
        baseBitmap = loaded
        workingBitmap = loaded?.copy(Bitmap.Config.ARGB_8888, true)
        revision++
    }

    fun rebuildWorkingBitmap() {
        val src = baseBitmap ?: return
        val copy = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(copy)
        val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { stroke ->
            drawStrokeOnCanvas(c, stroke, erasePaint)
        }
        workingBitmap = copy
        revision++
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(10.dp),
            color = OpticalWhite,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RITOCCO SCONTORNO MANUALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuscanBronze
                        )
                        Text(
                            text = garmentName,
                            style = MaterialTheme.typography.titleLarge,
                            color = ArchitecturalInk,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Chiudi", tint = ArchitecturalInk)
                    }
                }

                Text(
                    text = "Passa il dito sullo sfondo o sulla gruccia per cancellare le imperfezioni.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Interactive Checkerboard + Editable Bitmap Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(WarmAlabaster, RoundedCornerShape(8.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(workingBitmap, brushRadiusBitmapPx) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val bmp = workingBitmap ?: return@detectDragGestures
                                    val mapped = mapCanvasToBitmap(offset, canvasSize, bmp) ?: return@detectDragGestures
                                    activePoints = listOf(mapped)
                                },
                                onDrag = { change, _ ->
                                    val bmp = workingBitmap ?: return@detectDragGestures
                                    val mapped = mapCanvasToBitmap(change.position, canvasSize, bmp)
                                        ?: return@detectDragGestures
                                    val prev = activePoints.lastOrNull()
                                    activePoints = activePoints + mapped
                                    if (prev != null) {
                                        val c = Canvas(bmp)
                                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                                            style = Paint.Style.STROKE
                                            strokeCap = Paint.Cap.ROUND
                                            strokeWidth = brushRadiusBitmapPx * 2f
                                        }
                                        c.drawLine(prev.first, prev.second, mapped.first, mapped.second, p)
                                        revision++
                                    }
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        strokes.add(EraseStroke(activePoints, brushRadiusBitmapPx))
                                        activePoints = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    activePoints = emptyList()
                                    rebuildWorkingBitmap()
                                }
                            )
                        }
                        .testTag("cutout_eraser_canvas"),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = workingBitmap
                    if (bmp == null) {
                        CircularProgressIndicator(color = TuscanBronze)
                    } else {
                        val imageBmp = remember(bmp, revision) { bmp.asImageBitmap() }
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle atelier checkerboard showing transparent areas
                            val tile = 18.dp.toPx()
                            val cols = (size.width / tile).toInt() + 1
                            val rows = (size.height / tile).toInt() + 1
                            for (r in 0..rows) {
                                for (c in 0..cols) {
                                    val isEven = (r + c) % 2 == 0
                                    drawRect(
                                        color = if (isEven) Color(0xFFF3EFE6) else Color(0xFFE5DDD0),
                                        topLeft = Offset(c * tile, r * tile),
                                        size = Size(tile, tile)
                                    )
                                }
                            }

                            val scale = min(
                                size.width / imageBmp.width.toFloat(),
                                size.height / imageBmp.height.toFloat()
                            )
                            val dstW = (imageBmp.width * scale).roundToInt()
                            val dstH = (imageBmp.height * scale).roundToInt()
                            val dstX = ((size.width - dstW) / 2f).roundToInt()
                            val dstY = ((size.height - dstH) / 2f).roundToInt()
                            drawImage(
                                image = imageBmp,
                                dstOffset = IntOffset(dstX, dstY),
                                dstSize = IntSize(dstW, dstH)
                            )
                        }
                    }
                }

                // Brush Size & Undo Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            16f to "Fine",
                            30f to "Medio",
                            48f to "Ampio"
                        ).forEach { (radius, label) ->
                            FilterChip(
                                selected = brushRadiusBitmapPx == radius,
                                onClick = { brushRadiusBitmapPx = radius },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = WarmAlabaster
                                )
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                strokes.removeAt(strokes.lastIndex)
                                rebuildWorkingBitmap()
                            }
                        },
                        enabled = strokes.isNotEmpty(),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, PaleGoldHairline),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Annulla tratto",
                            tint = ArchitecturalInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ANNULLA", style = MaterialTheme.typography.labelSmall, color = ArchitecturalInk)
                    }
                }

                // Save Button
                Button(
                    onClick = {
                        val finalBmp = workingBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                        if (finalBmp != null) {
                            onSaveEditedBitmap(finalBmp)
                        }
                    },
                    enabled = workingBitmap != null,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArchitecturalInk,
                        contentColor = OpticalWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_edited_cutout_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SALVA RITAGLIO PULITO", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun mapCanvasToBitmap(
    canvasOffset: Offset,
    canvasSize: IntSize,
    bitmap: Bitmap
): Pair<Float, Float>? {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return null
    val scale = min(
        canvasSize.width.toFloat() / bitmap.width.toFloat(),
        canvasSize.height.toFloat() / bitmap.height.toFloat()
    )
    if (scale <= 0f) return null
    val dstW = bitmap.width * scale
    val dstH = bitmap.height * scale
    val left = (canvasSize.width - dstW) / 2f
    val top = (canvasSize.height - dstH) / 2f
    val bx = ((canvasOffset.x - left) / scale).coerceIn(0f, bitmap.width.toFloat())
    val by = ((canvasOffset.y - top) / scale).coerceIn(0f, bitmap.height.toFloat())
    return bx to by
}

private fun drawStrokeOnCanvas(canvas: Canvas, stroke: EraseStroke, paint: Paint) {
    if (stroke.points.isEmpty()) return
    paint.strokeWidth = stroke.radiusPx * 2f
    if (stroke.points.size == 1) {
        val pt = stroke.points.first()
        paint.style = Paint.Style.FILL
        canvas.drawCircle(pt.first, pt.second, stroke.radiusPx, paint)
        paint.style = Paint.Style.STROKE
        return
    }
    val path = Path()
    path.moveTo(stroke.points[0].first, stroke.points[0].second)
    for (i in 1 until stroke.points.size) {
        path.lineTo(stroke.points[i].first, stroke.points[i].second)
    }
    canvas.drawPath(path, paint)
}
