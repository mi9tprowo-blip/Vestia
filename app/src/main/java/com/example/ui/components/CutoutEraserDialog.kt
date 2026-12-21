package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.util.loadBitmapFromUriAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private data class EraseStroke(
    val points: List<Pair<Float, Float>>,
    val radiusPx: Float
)

/**
 * Full-screen interactive touch eraser to refine residual background edges left by
 * automatic cutout segmentation. Decodes with EXIF & downsampling on Dispatchers.IO,
 * handles failures cleanly, caches the checkerboard, and supports Undo.
 */
@Composable
fun CutoutEraserDialog(
    photoUri: String,
    garmentName: String,
    onDismiss: () -> Unit,
    onSaveEditedBitmap: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var displayImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var brushRadiusBitmapPx by remember { mutableFloatStateOf(30f) } // Matches "Medio" chip
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val strokes = remember { mutableStateListOf<EraseStroke>() }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    val erasePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }

    LaunchedEffect(photoUri) {
        loadError = false
        val loaded = loadBitmapFromUriAsync(context, Uri.parse(photoUri), maxSide = 1024)
        if (loaded == null) {
            loadError = true
            return@LaunchedEffect
        }
        val mutableCopy = withContext(Dispatchers.Default) {
            loaded.copy(Bitmap.Config.ARGB_8888, true)
        }
        baseBitmap = loaded
        workingBitmap = mutableCopy
        displayImage = mutableCopy.asImageBitmap()
        revision++
    }

    DisposableEffect(Unit) {
        onDispose {
            baseBitmap?.takeIf { !it.isRecycled }?.recycle()
            workingBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    fun rebuildWorkingBitmapAsync() {
        val src = baseBitmap ?: return
        val snapshot = strokes.toList()
        scope.launch {
            val rebuilt = withContext(Dispatchers.Default) {
                val copy = src.copy(Bitmap.Config.ARGB_8888, true)
                val c = Canvas(copy)
                val localPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                snapshot.forEach { stroke ->
                    drawStrokeOnCanvas(c, stroke, localPaint)
                }
                copy
            }
            val old = workingBitmap
            workingBitmap = rebuilt
            displayImage = rebuilt.asImageBitmap()
            revision++
            if (old != null && old !== rebuilt && !old.isRecycled) {
                old.recycle()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RITOCCO SCONTORNO MANUALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.secondary
                        )
                        Text(
                            text = garmentName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Chiudi",
                            tint = colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "Passi il dito sullo sfondo o sulla gruccia per rimuovere eventuali imperfezioni.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(workingBitmap, brushRadiusBitmapPx) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val bmp = workingBitmap ?: return@detectDragGestures
                                    val mapped = mapCanvasToBitmap(offset, canvasSize, bmp)
                                        ?: return@detectDragGestures
                                    activePoints = listOf(mapped)
                                    // Draw initial dot immediately so single taps match Undo/rebuild rendering
                                    val c = Canvas(bmp)
                                    erasePaint.style = Paint.Style.FILL
                                    c.drawCircle(mapped.first, mapped.second, brushRadiusBitmapPx, erasePaint)
                                    erasePaint.style = Paint.Style.STROKE
                                    displayImage = bmp.asImageBitmap()
                                    revision++
                                },
                                onDrag = { change, _ ->
                                    val bmp = workingBitmap ?: return@detectDragGestures
                                    val mapped = mapCanvasToBitmap(change.position, canvasSize, bmp)
                                        ?: return@detectDragGestures
                                    val prev = activePoints.lastOrNull()
                                    activePoints = activePoints + mapped
                                    if (prev != null) {
                                        val c = Canvas(bmp)
                                        erasePaint.strokeWidth = brushRadiusBitmapPx * 2f
                                        c.drawLine(prev.first, prev.second, mapped.first, mapped.second, erasePaint)
                                        displayImage = bmp.asImageBitmap()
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
                                    rebuildWorkingBitmapAsync()
                                }
                            )
                        }
                        .testTag("cutout_eraser_canvas"),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadError -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BrokenImage,
                                    contentDescription = null,
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Impossibile caricare l'immagine per il ritocco manuale.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        displayImage == null -> {
                            CircularProgressIndicator(color = colorScheme.secondary)
                        }
                        else -> {
                            val imageBmp = displayImage!!
                            val evenColor = colorScheme.surfaceVariant
                            val oddColor = colorScheme.outline.copy(alpha = 0.45f)
                            val checkerTick = revision
                            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                // Reference revision cleanly so Compose redraws on stroke updates
                                val _redraw = checkerTick
                                val tile = 18.dp.toPx()
                                val cols = (size.width / tile).toInt() + 1
                                val rows = (size.height / tile).toInt() + 1
                                for (r in 0..rows) {
                                    for (c in 0..cols) {
                                        drawRect(
                                            color = if ((r + c) % 2 == 0) evenColor else oddColor,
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
                }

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
                            VestiaFilterChip(
                                selected = brushRadiusBitmapPx == radius,
                                onClick = { brushRadiusBitmapPx = radius },
                                label = label
                            )
                        }
                    }
                    VestiaSecondaryButton(
                        onClick = {
                            if (strokes.isNotEmpty()) {
                                strokes.removeAt(strokes.lastIndex)
                                rebuildWorkingBitmapAsync()
                            }
                        },
                        enabled = strokes.isNotEmpty() && !isSaving,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Annulla ultimo tratto",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ANNULLA", style = MaterialTheme.typography.labelSmall)
                    }
                }

                VestiaPrimaryButton(
                    onClick = {
                        val bmp = workingBitmap ?: return@VestiaPrimaryButton
                        if (isSaving) return@VestiaPrimaryButton
                        isSaving = true
                        scope.launch {
                            val finalBmp = withContext(Dispatchers.Default) {
                                bmp.copy(Bitmap.Config.ARGB_8888, false)
                            }
                            onSaveEditedBitmap(finalBmp)
                        }
                    },
                    enabled = workingBitmap != null && !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_edited_cutout_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isSaving) "SALVATAGGIO..." else "SALVA RITAGLIO PULITO",
                        style = MaterialTheme.typography.labelMedium
                    )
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
