package com.bulent.smartnote.ink

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.HistoricalChange
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.bulent.smartnote.core.model.Bounds
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint
import com.bulent.smartnote.core.model.Tool

/**
 * Mürekkep yüzeyi.
 *
 * - Girdi `pointerInput` ile toplanır; kalem (stylus) ve parmak ayrılır, [PalmFilter]
 *   avuç içi dokunuşlarını eler.
 * - Çizim sırasında noktalar canlı olarak çizilir (ıslak mürekkep); parmak kalkınca
 *   vektörel [Stroke] üretilip [onStrokeFinished] ile bildirilir. Raster görüntü üretilmez.
 * - Sayfa koordinatları yüzey pikselidir; yakınlaştırma/kaydırma sonraki adımdadır.
 *
 * Modlar:
 * - [erasing] açıkken (veya S Pen'in silgi ucuyla) dokunuş çizim üretmez; silgi yoluna
 *   [eraserRadiusDp] kadar yaklaşan çizimler [onStrokesErased] ile bildirilir.
 * - [lassoMode] açıkken serbest sürükleme kement çizer ve [onLassoFinished] ile poligonu verir;
 *   seçili çizimlerin sınır kutusunun içinden başlayan sürükleme ise seçimi taşır ve parmak
 *   kalkınca [onSelectionMoved] ile kaydırmayı bildirir.
 * - [panMode] açıkken sürükleme çizim üretmez; [onPan] ile görünümü kaydırma deltası verir.
 * - [onTransform] verilmişse iki parmak aynı anda basınca jest yakınlaştırma/kaydırma olarak
 *   yürütülür; o ana kadarki yarım çizim, kement veya silme atılır.
 *
 * İki parmaklı jestte odak ve kaydırma **sayfa koordinatındadır** (katman ölçeği işaretçi
 * konumlarına Compose tarafından uygulanır); ekran koordinatına çevirmek çağırana aittir.
 *
 * Basınç, çizgi kalınlığını segment bazında değiştirir; basınç bilgisi olmayan
 * işaretçilerde (fare, parmak) sabit kalınlık kullanılır.
 */
@Composable
fun InkSurface(
    preset: BrushPreset,
    pageId: PageId,
    layerId: LayerId,
    strokes: List<Stroke>,
    nextZ: Int,
    onStrokeFinished: (Stroke) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.White,
    erasing: Boolean = false,
    eraserRadiusDp: Float = 18f,
    onStrokesErased: (Set<StrokeId>) -> Unit = {},
    lassoMode: Boolean = false,
    selectedStrokeIds: Set<StrokeId> = emptySet(),
    onLassoFinished: (List<StrokePoint>) -> Unit = {},
    onSelectionMoved: (Float, Float) -> Unit = { _, _ -> },
    panMode: Boolean = false,
    onPan: (Float, Float) -> Unit = { _, _ -> },
    onTransform: ((zoom: Float, panX: Float, panY: Float, focalX: Float, focalY: Float) -> Unit)? = null,
    palmFilter: PalmFilter = remember { PalmFilter() },
) {
    var livePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var eraserPath by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var lassoPath by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    // nextZ her çizimden sonra değişir; pointerInput anahtarına konursa jest işleyicisi yeniden
    // başlar ve hemen başlayan sıradaki çizim kaybolabilir. Güncel değer burada okunur.
    val latestNextZ = rememberUpdatedState(nextZ)
    val latestStrokes = rememberUpdatedState(strokes)
    val latestErasing = rememberUpdatedState(erasing)
    val latestLassoMode = rememberUpdatedState(lassoMode)
    val latestPanMode = rememberUpdatedState(panMode)
    val latestOnTransform = rememberUpdatedState(onTransform)
    val latestSelection = rememberUpdatedState(selectedStrokeIds)

    Box(modifier = modifier.background(backgroundColor)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(preset, pageId, layerId) {
                    val eraserRadiusPx = eraserRadiusDp.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val tool = down.type.toPointerTool()
                        if (!palmFilter.shouldAccept(tool, down.uptimeMillis)) {
                            return@awaitEachGesture
                        }
                        if (tool == PointerTool.STYLUS) palmFilter.onStylusDown(down.uptimeMillis)

                        if (latestErasing.value || tool == PointerTool.ERASER) {
                            val erasePath = mutableListOf(down.toSample(tool).toEraserPoint())
                            eraserPath = erasePath.toList()
                            val erasePointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                if (takeOverAsPinch(event, latestOnTransform.value)) {
                                    eraserPath = emptyList()
                                    return@awaitEachGesture
                                }
                                val change = event.changes
                                    .firstOrNull { it.id == erasePointerId } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                if (palmFilter.shouldAccept(tool, change.uptimeMillis)) {
                                    erasePath += change.toSample(tool).toEraserPoint()
                                    change.consume()
                                }
                                eraserPath = erasePath.toList()
                            }
                            val hits = EraserMatcher.hitStrokeIds(
                                strokes = latestStrokes.value,
                                path = erasePath,
                                radiusPx = eraserRadiusPx,
                            )
                            eraserPath = emptyList()
                            if (hits.isNotEmpty()) onStrokesErased(hits)
                            return@awaitEachGesture
                        }

                        if (latestPanMode.value) {
                            val panPointerId = down.id
                            var last = down.position
                            while (true) {
                                val event = awaitPointerEvent()
                                if (takeOverAsPinch(event, latestOnTransform.value)) return@awaitEachGesture
                                val change = event.changes
                                    .firstOrNull { it.id == panPointerId } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.position - last
                                last = change.position
                                change.consume()
                                if (delta != Offset.Zero) onPan(delta.x, delta.y)
                            }
                            return@awaitEachGesture
                        }

                        if (latestLassoMode.value) {
                            val selectionBounds = selectionBounds(
                                latestStrokes.value,
                                latestSelection.value,
                            )
                            if (selectionBounds != null &&
                                selectionBounds.contains(down.position.x, down.position.y)
                            ) {
                                val pointerId = down.id
                                var last = down.position
                                dragDelta = Offset.Zero
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (takeOverAsPinch(event, latestOnTransform.value)) {
                                        dragDelta = Offset.Zero
                                        return@awaitEachGesture
                                    }
                                    val change = event.changes
                                        .firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    dragDelta += change.position - last
                                    last = change.position
                                    change.consume()
                                }
                                val delta = dragDelta
                                dragDelta = Offset.Zero
                                if (delta != Offset.Zero) onSelectionMoved(delta.x, delta.y)
                                return@awaitEachGesture
                            }

                            val polygon = mutableListOf(down.toSample(tool).toEraserPoint())
                            lassoPath = polygon.toList()
                            val lassoPointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                if (takeOverAsPinch(event, latestOnTransform.value)) {
                                    lassoPath = emptyList()
                                    return@awaitEachGesture
                                }
                                val change = event.changes
                                    .firstOrNull { it.id == lassoPointerId } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                if (palmFilter.shouldAccept(tool, change.uptimeMillis)) {
                                    polygon += change.toSample(tool).toEraserPoint()
                                    change.consume()
                                }
                                lassoPath = polygon.toList()
                            }
                            lassoPath = emptyList()
                            onLassoFinished(polygon.toList())
                            return@awaitEachGesture
                        }

                        val builder = StrokeBuilder(
                            pageId = pageId,
                            layerId = layerId,
                            preset = preset,
                            z = latestNextZ.value,
                        )
                        builder.add(down.toSample(tool))
                        livePoints = builder.snapshot()

                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            if (takeOverAsPinch(event, latestOnTransform.value)) {
                                livePoints = emptyList()
                                return@awaitEachGesture
                            }
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                            // Hızlı çizimde kaybolan ara noktalar: geçmiş örnekler sırayla eklenir.
                            for (historical in change.historical) {
                                if (palmFilter.shouldAccept(tool, historical.uptimeMillis)) {
                                    builder.add(historical.toSample(tool))
                                }
                            }

                            if (!change.pressed) {
                                if (tool == PointerTool.STYLUS) palmFilter.onStylusUp(change.uptimeMillis)
                                change.consume()
                                break
                            }

                            if (palmFilter.shouldAccept(tool, change.uptimeMillis)) {
                                builder.add(change.toSample(tool))
                                if (tool == PointerTool.STYLUS) palmFilter.onStylusMove(change.uptimeMillis)
                                change.consume()
                            }
                            livePoints = builder.snapshot()
                        }

                        val finished = builder.build()
                        livePoints = emptyList()
                        if (finished != null) onStrokeFinished(finished)
                    }
                },
        ) {
            val shift = dragDelta
            // Fosforlu kalem mürekkebin altında çizilir; diğer çizimler kendi sırasını korur.
            inkDrawOrder(strokes).forEach { stroke ->
                val selected = stroke.id in selectedStrokeIds
                val points = if (selected && shift != Offset.Zero) {
                    stroke.points.map { point ->
                        point.copy(x = point.x + shift.x, y = point.y + shift.y)
                    }
                } else {
                    stroke.points
                }
                drawInk(
                    points = points,
                    color = Color(stroke.colorArgb),
                    baseWidthPx = stroke.widthPx * density,
                    opacity = stroke.opacity,
                    pressureSensitive = stroke.tool != Tool.HIGHLIGHTER,
                )
            }
            if (selectedStrokeIds.isNotEmpty()) {
                selectionBounds(strokes, selectedStrokeIds)?.let { bounds ->
                    drawSelectionBounds(
                        left = bounds.left + shift.x,
                        top = bounds.top + shift.y,
                        right = bounds.right + shift.x,
                        bottom = bounds.bottom + shift.y,
                    )
                }
            }
            if (lassoPath.size >= 2) {
                val color = Color(0x993F51B5)
                for (index in 1 until lassoPath.size) {
                    val start = lassoPath[index - 1]
                    val end = lassoPath[index]
                    drawLine(
                        color = color,
                        start = Offset(start.x, start.y),
                        end = Offset(end.x, end.y),
                        strokeWidth = 2f * density,
                        cap = StrokeCap.Round,
                    )
                }
                val first = lassoPath.first()
                val last = lassoPath.last()
                drawLine(
                    color = color,
                    start = Offset(last.x, last.y),
                    end = Offset(first.x, first.y),
                    strokeWidth = 2f * density,
                    cap = StrokeCap.Round,
                )
            }
            if (eraserPath.isNotEmpty()) {
                // Silgi geri bildirimi: yolun üzerinde yarı saydam leke.
                val radius = eraserRadiusDp.dp.toPx()
                eraserPath.forEach { point ->
                    drawCircle(
                        color = Color(0x33FF5252),
                        radius = radius,
                        center = Offset(point.x, point.y),
                    )
                }
            }
            if (livePoints.isNotEmpty()) {
                drawInk(
                    points = livePoints,
                    color = Color(preset.colorArgb),
                    baseWidthPx = preset.widthPx * density,
                    // Islak mürekkep: kalem kalkınca tam opaklığa kurur.
                    opacity = (preset.opacity * 0.9f).coerceIn(0f, 1f),
                    pressureSensitive = preset.tool != Tool.HIGHLIGHTER,
                )
            }
        }
    }
}

/**
 * İki veya daha fazla parmak basılıysa jesti yakınlaştırma/kaydırma olarak devralır ve
 * [onTransform] ile besler; parmak sayısı ikiye düşünce döner. Çağıran, yarım kalan çizimi,
 * kementi veya silmeyi atmalıdır. Jest devralınmadıysa `false`.
 */
private suspend fun AwaitPointerEventScope.takeOverAsPinch(
    event: PointerEvent,
    onTransform: ((Float, Float, Float, Float, Float) -> Unit)?,
): Boolean {
    if (onTransform == null) return false
    var pressedCount = event.changes.count { it.pressed }
    if (pressedCount < 2) return false
    event.changes.forEach { it.consume() }
    while (true) {
        val next = awaitPointerEvent()
        next.changes.forEach { it.consume() }
        val nextPressed = next.changes.count { it.pressed }
        if (nextPressed < 2) return true
        // Parmak sayısı değiştiği olayda mesafe oranı anlamsızdır; taban yenilenir.
        if (nextPressed == pressedCount) {
            val zoom = next.calculateZoom()
            val pan = next.calculatePan()
            val centroid = next.calculateCentroid()
            if (centroid != Offset.Unspecified) {
                onTransform(zoom, pan.x, pan.y, centroid.x, centroid.y)
            }
        }
        pressedCount = nextPressed
    }
}

/** Seçili çizimlerin sınır kutusu; seçim boşsa `null`. */
internal fun selectionBounds(
    strokes: List<Stroke>,
    selectedStrokeIds: Set<StrokeId>,
): Bounds? {
    if (selectedStrokeIds.isEmpty()) return null
    val points = strokes
        .filter { it.id in selectedStrokeIds }
        .flatMap { it.points }
    return Bounds.of(points)
}

private fun Bounds.contains(x: Float, y: Float): Boolean =
    x >= left && x <= right && y >= top && y <= bottom

private fun DrawScope.drawSelectionBounds(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
) {
    val width = (right - left).coerceAtLeast(1f)
    val height = (bottom - top).coerceAtLeast(1f)
    drawRect(
        color = Color(0xCC3F51B5),
        topLeft = Offset(left, top),
        size = Size(width, height),
        style = StrokeStyle(
            width = 2f * density,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(10f * density, 8f * density),
            ),
        ),
    )
}

private fun InkSample.toEraserPoint(): StrokePoint = StrokePoint(x = x, y = y)

private fun PointerType.toPointerTool(): PointerTool = when (this) {
    PointerType.Stylus -> PointerTool.STYLUS
    PointerType.Eraser -> PointerTool.ERASER
    PointerType.Touch -> PointerTool.FINGER
    else -> PointerTool.UNKNOWN
}

private fun PointerInputChange.toSample(tool: PointerTool): InkSample = InkSample(
    x = position.x,
    y = position.y,
    // Parmak/fare basınç raporlamaz; tam basınç kabul edilir (sabit kalınlık).
    pressure = if (tool == PointerTool.FINGER || pressure <= 0f) 1f else pressure,
    tiltX = 0f,
    tiltY = 0f,
    uptimeMillis = uptimeMillis,
)

/** Toplu (historical) örnekler basınç/eğim taşımaz; konum ve zaman yeterlidir. */
private fun HistoricalChange.toSample(tool: PointerTool): InkSample = InkSample(
    x = position.x,
    y = position.y,
    pressure = 1f,
    tiltX = 0f,
    tiltY = 0f,
    uptimeMillis = uptimeMillis,
)

/**
 * Bir segmentin çizgi kalınlığı. [pressureSensitive] kapalıyken (fosforlu kalem) basınç
 * kalınlığı değiştirmez; uç sabit genişlikte kalır. Basınç 1'de iki durum da taban genişliği verir.
 */
internal fun segmentWidthPx(
    baseWidthPx: Float,
    pressure: Float,
    pressureSensitive: Boolean,
): Float = if (pressureSensitive) {
    baseWidthPx * (0.45f + 0.55f * pressure.coerceIn(0f, 1f))
} else {
    baseWidthPx
}

/**
 * Çizim sırası: fosforlu kalem çizimleri mürekkebin **altında** kalır. Kotlin'in `sortedBy`
 * sıralaması kararlıdır; fosforlu çizimler kendi aralarındaki ve diğer çizimler kendi
 * aralarındaki sırayı korur.
 */
internal fun inkDrawOrder(strokes: List<Stroke>): List<Stroke> =
    strokes.sortedBy { stroke -> if (stroke.tool == Tool.HIGHLIGHTER) 0 else 1 }

/**
 * Noktaları basınca duyarlı segmentler olarak çizer. Tek nokta, yuvarlak bir nokta olarak
 * çizilir (kalemi ekrana bir kez dokundurma).
 */
internal fun DrawScope.drawInk(
    points: List<StrokePoint>,
    color: Color,
    baseWidthPx: Float,
    opacity: Float,
    pressureSensitive: Boolean = true,
) {
    if (points.isEmpty()) return
    val alpha = opacity.coerceIn(0f, 1f)
    if (points.size == 1) {
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = baseWidthPx / 2f,
            center = Offset(points[0].x, points[0].y),
        )
        return
    }
    for (index in 1 until points.size) {
        val start = points[index - 1]
        val end = points[index]
        val pressure = (start.normalizedPressure() + end.normalizedPressure()) / 2f
        val width = segmentWidthPx(baseWidthPx, pressure, pressureSensitive)
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(start.x, start.y),
            end = Offset(end.x, end.y),
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
    }
}

private fun StrokePoint.normalizedPressure(): Float =
    (pressure.toFloat() / StrokePoint.MAX_PRESSURE).coerceIn(0f, 1f)
