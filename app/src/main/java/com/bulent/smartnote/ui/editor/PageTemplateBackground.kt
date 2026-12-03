package com.bulent.smartnote.ui.editor

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.core.model.TemplateKind
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Yerleşik sayfa zeminini çizer. Sayfa koordinatları mürekkeple aynı yüzeyi kullanır; şablon
 * çizgileri ekran boyutuna oranlanır, böylece yakınlaştırma gelene kadar mürekkeple hizalanır.
 *
 * Günlük/haftalık plan etiketleri elle girilmez: plana geçiş anında tabletten alınan
 * [plannerDate] (yoksa sayfanın oluşturma anı) tabletin saat dilimine göre yerelleştirilmiş tarih,
 * gün ve saat metinlerine çevrilir. Böylece plan notu açıldığında tarih bilgisi kendiliğinden
 * gelir; plana sonradan geçilirse tarih eski sayfa tarihine değil, geçiş anına düşer.
 */
@Composable
fun PageTemplateBackground(
    templateId: String,
    createdAt: Long,
    plannerDate: Long?,
    modifier: Modifier = Modifier,
) {
    val template = PageTemplate.fromId(templateId) ?: PageTemplate.Blank
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val markerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val locale = LocalConfiguration.current.locales[0]
    val planDate = plannerDate ?: createdAt
    val plannerLabels = remember(template.kind, planDate, locale) {
        plannerLabelsFor(template.kind, planDate, locale)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("$TEMPLATE_TAG_PREFIX-${template.kind.storageKey}")
            .semantics {
                plannerLabels?.let { contentDescription = it.description }
            },
    ) {
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = markerColor.toArgb()
            textSize = 12.sp.toPx()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        when (template.kind) {
            TemplateKind.BLANK -> Unit
            TemplateKind.RULED -> {
                val spacing = size.height / 24f
                var y = spacing
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    y += spacing
                }
            }

            TemplateKind.GRID -> {
                val spacing = size.width / 20f
                drawGrid(spacing = spacing, color = lineColor)
            }

            TemplateKind.DOT -> {
                val spacing = size.width / 20f
                var x = spacing
                while (x < size.width) {
                    var y = spacing
                    while (y < size.height) {
                        drawCircle(markerColor, radius = 1.2.dp.toPx(), center = Offset(x, y))
                        y += spacing
                    }
                    x += spacing
                }
            }

            TemplateKind.CORNELL -> {
                val cueX = size.width * 0.28f
                val summaryY = size.height * 0.82f
                drawLine(markerColor, Offset(cueX, 0f), Offset(cueX, size.height), 1.5.dp.toPx())
                drawLine(
                    markerColor,
                    Offset(0f, summaryY),
                    Offset(size.width, summaryY),
                    1.5.dp.toPx(),
                )
                drawLine(
                    lineColor,
                    Offset(0f, size.height * 0.18f),
                    Offset(size.width, size.height * 0.18f),
                    1.dp.toPx(),
                )
            }

            TemplateKind.ENGINEERING -> {
                val fine = 32.dp.toPx()
                drawGrid(spacing = fine, color = lineColor.copy(alpha = 0.35f))
                drawGrid(spacing = fine * 5f, color = markerColor)
            }

            TemplateKind.ISOMETRIC -> {
                val spacing = 48.dp.toPx()
                val slope = 1.732f
                var x = -size.height * slope
                while (x < size.width) {
                    drawLine(
                        lineColor,
                        Offset(x, 0f),
                        Offset(x + size.height * slope, size.height),
                        1.dp.toPx(),
                    )
                    drawLine(
                        lineColor,
                        Offset(x + size.height * slope, 0f),
                        Offset(x, size.height),
                        1.dp.toPx(),
                    )
                    x += spacing
                }
            }

            TemplateKind.DAILY_PLANNER -> {
                val header = size.height * 0.13f
                val titleLine = size.height * 0.07f
                val bottom = size.height * 0.92f
                val timeX = size.width * 0.18f
                val taskX = size.width * 0.9f
                val rows = 13
                val rowHeight = (bottom - header) / rows
                val box = 10.dp.toPx()

                drawLine(markerColor, Offset(0f, titleLine), Offset(size.width, titleLine), 1.dp.toPx())
                drawLine(markerColor, Offset(0f, header), Offset(size.width, header), 1.5.dp.toPx())
                drawLine(markerColor, Offset(timeX, header), Offset(timeX, bottom), 1.5.dp.toPx())
                for (index in 0..rows) {
                    val y = header + rowHeight * index
                    drawLine(lineColor, Offset(timeX, y), Offset(size.width, y), 1.dp.toPx())
                }
                for (index in 0 until rows) {
                    val y = header + rowHeight * (index + 0.5f)
                    drawRect(
                        color = lineColor,
                        topLeft = Offset(taskX, y - box / 2f),
                        size = Size(box, box),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }

                plannerLabels?.let { labels ->
                    drawText(
                        canvas = drawContext.canvas.nativeCanvas,
                        paint = labelPaint,
                        text = labels.title,
                        x = 8.dp.toPx(),
                        baseline = titleLine - 6.dp.toPx(),
                    )
                    labels.timeSlots.forEachIndexed { index, slot ->
                        drawText(
                            canvas = drawContext.canvas.nativeCanvas,
                            paint = labelPaint,
                            text = slot,
                            x = 6.dp.toPx(),
                            baseline = header +
                                rowHeight * (index + 0.5f) +
                                labelPaint.textSize / 3f,
                        )
                    }
                }
            }

            TemplateKind.WEEKLY_PLANNER -> {
                val header = size.height * 0.14f
                val bodyTop = size.height * 0.22f
                val bottom = size.height * 0.92f
                val columns = 7
                val columnWidth = size.width / columns
                val rows = 9
                val rowHeight = (bottom - bodyTop) / rows

                drawLine(markerColor, Offset(0f, header), Offset(size.width, header), 1.5.dp.toPx())
                drawLine(markerColor, Offset(0f, bodyTop), Offset(size.width, bodyTop), 1.5.dp.toPx())
                for (column in 0..columns) {
                    val x = columnWidth * column
                    drawLine(markerColor, Offset(x, header), Offset(x, bottom), 1.5.dp.toPx())
                }
                for (row in 0..rows) {
                    val y = bodyTop + rowHeight * row
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }

                plannerLabels?.let { labels ->
                    drawText(
                        canvas = drawContext.canvas.nativeCanvas,
                        paint = labelPaint,
                        text = labels.title,
                        x = 8.dp.toPx(),
                        baseline = header - 6.dp.toPx(),
                    )
                    labels.weekDays.forEachIndexed { index, day ->
                        val center = columnWidth * index + columnWidth / 2f
                        drawText(
                            canvas = drawContext.canvas.nativeCanvas,
                            paint = labelPaint,
                            text = day,
                            x = center - labelPaint.measureText(day) / 2f,
                            baseline = header + (bodyTop - header) * 0.4f + labelPaint.textSize / 3f,
                        )
                    }
                    labels.weekDates.forEachIndexed { index, date ->
                        val center = columnWidth * index + columnWidth / 2f
                        drawText(
                            canvas = drawContext.canvas.nativeCanvas,
                            paint = labelPaint,
                            text = date,
                            x = center - labelPaint.measureText(date) / 2f,
                            baseline = bodyTop - 6.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrid(spacing: Float, color: Color) {
    var x = spacing
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f, cap = StrokeCap.Square)
        x += spacing
    }
    var y = spacing
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f, cap = StrokeCap.Square)
        y += spacing
    }
}

private fun drawText(
    canvas: android.graphics.Canvas,
    paint: Paint,
    text: String,
    x: Float,
    baseline: Float,
) {
    canvas.drawText(text, x, baseline, paint)
}

/**
 * Plan etiketlerini tablet saati ve sayfanın oluşturulma anından üretir. Saat dilimi cihazın
 * varsayılan dilimidir; dil ise etkin uygulama yapılandırmasından gelir.
 */
private fun plannerLabelsFor(
    kind: TemplateKind,
    createdAt: Long,
    locale: Locale,
): PlannerLabels? {
    if (kind != TemplateKind.DAILY_PLANNER && kind != TemplateKind.WEEKLY_PLANNER) return null

    val instant = Instant.ofEpochMilli(createdAt.takeIf { it > 0L } ?: System.currentTimeMillis())
    val date = instant.atZone(ZoneId.systemDefault()).toLocalDate()
    return if (kind == TemplateKind.DAILY_PLANNER) {
        dailyLabels(date, locale)
    } else {
        weeklyLabels(date, locale)
    }
}

private fun dailyLabels(date: LocalDate, locale: Locale): PlannerLabels {
    val title = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", locale))
    val timeSlots = (8..20).map { hour -> String.format(locale, "%02d:00", hour) }
    return PlannerLabels(
        isoDate = date.toString(),
        title = title,
        timeSlots = timeSlots,
        weekDays = emptyList(),
        weekDates = emptyList(),
    )
}

private fun weeklyLabels(date: LocalDate, locale: Locale): PlannerLabels {
    val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val shortDate = DateTimeFormatter.ofPattern("d MMM", locale)
    val shortDay = DateTimeFormatter.ofPattern("EEE", locale)
    val dayOfMonth = DateTimeFormatter.ofPattern("d", locale)
    val title = "${weekStart.format(shortDate)} – ${weekEnd.format(shortDate)} " +
        weekEnd.format(DateTimeFormatter.ofPattern("yyyy", locale))
    val days = (0L..6L).map { offset -> weekStart.plusDays(offset) }
    return PlannerLabels(
        isoDate = weekStart.toString(),
        title = title,
        timeSlots = emptyList(),
        weekDays = days.map { it.format(shortDay) },
        weekDates = days.map { it.format(dayOfMonth) },
    )
}

private data class PlannerLabels(
    val isoDate: String,
    val title: String,
    val timeSlots: List<String>,
    val weekDays: List<String>,
    val weekDates: List<String>,
) {
    /** Ekran okuyucu ve testler için tarih bilgisini de taşıyan açıklama. */
    val description: String = "plan:$isoDate; $title"
}

const val TEMPLATE_TAG_PREFIX = "page-template"
