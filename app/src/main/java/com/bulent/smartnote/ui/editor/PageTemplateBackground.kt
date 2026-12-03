package com.bulent.smartnote.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.bulent.smartnote.core.model.PageTemplate
import com.bulent.smartnote.core.model.TemplateKind

/**
 * Yerleşik sayfa zeminini çizer. Sayfa koordinatları mürekkeple aynı yüzeyi kullanır; şablon
 * çizgileri ekran boyutuna oranlanır, böylece yakınlaştırma gelene kadar mürekkeple hizalanır.
 * İçe aktarılmış bir zemin varsa düzenleyici bu katmanı göstermez.
 */
@Composable
fun PageTemplateBackground(
    templateId: String,
    modifier: Modifier = Modifier,
) {
    val template = PageTemplate.fromId(templateId) ?: PageTemplate.Blank
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val markerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("$TEMPLATE_TAG_PREFIX-${template.kind.storageKey}"),
    ) {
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

const val TEMPLATE_TAG_PREFIX = "page-template"
