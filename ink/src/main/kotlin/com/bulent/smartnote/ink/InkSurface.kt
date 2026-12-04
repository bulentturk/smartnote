package com.bulent.smartnote.ink

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.HistoricalChange
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint

/**
 * Mürekkep yüzeyi.
 *
 * - Girdi `pointerInput` ile toplanır; kalem (stylus) ve parmak ayrılır, [PalmFilter]
 *   avuç içi dokunuşlarını eler.
 * - Çizim sırasında noktalar canlı olarak çizilir (ıslak mürekkep); parmak kalkınca
 *   vektörel [Stroke] üretilip [onStrokeFinished] ile bildirilir. Raster görüntü üretilmez.
 * - Sayfa koordinatları yüzey pikselidir; yakınlaştırma/kaydırma sonraki adımdadır.
 *
 * Basınç, çizgi kalınlığını segment bazında değiştirir; basınç bilgisi olmayan
 * işaretçilerde (fare, parmak) sabit kalınlık kullanılır.
 *
 * [erasing] açıkken (veya S Pen'in silgi ucuyla) dokunuş çizim üretmez; silgi yoluna
 * [eraserRadiusDp] kadar yaklaşan çizimler [onStrokesErased] ile bildirilir.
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
    palmFilter: PalmFilter = remember { PalmFilter() },
) {
    var livePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var eraserPath by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    // nextZ her çizimden sonra değişir; pointerInput anahtarına konursa jest işleyicisi yeniden
    // başlar ve hemen başlayan sıradaki çizim kaybolabilir. Güncel değer burada okunur.
    val latestNextZ = rememberUpdatedState(nextZ)
    val latestStrokes = rememberUpdatedState(strokes)
    val latestErasing = rememberUpdatedState(erasing)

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
            strokes.forEach { stroke ->
                drawInk(
                    points = stroke.points,
                    color = Color(stroke.colorArgb),
                    baseWidthPx = stroke.widthPx * density,
                    opacity = stroke.opacity,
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
                )
            }
        }
    }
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
 * Noktaları basınca duyarlı segmentler olarak çizer. Tek nokta, yuvarlak bir nokta olarak
 * çizilir (kalemi ekrana bir kez dokundurma).
 */
internal fun DrawScope.drawInk(
    points: List<StrokePoint>,
    color: Color,
    baseWidthPx: Float,
    opacity: Float,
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
        val width = baseWidthPx * (0.45f + 0.55f * pressure)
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
