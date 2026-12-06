package com.bulent.smartnote.pdf

import android.graphics.Canvas
import android.graphics.Paint

/**
 * Açıklama çizimini PDF tuvaline **vektörel** olarak yazar. Noktalar sayfa puntosunda olduğu için
 * dönüşümler (döndürme, kırpma) tuval matrisiyle uygulanır ve çizgi kalınlığı puntoda kalır.
 */
internal object PdfInkPainter {

    fun draw(canvas: Canvas, stroke: PdfAnnotationStroke) {
        if (stroke.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            alpha = (stroke.opacity.coerceIn(0f, 1f) * 255f).toInt()
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = stroke.widthPoints
        }
        val points = stroke.points
        if (points.size == 1) {
            canvas.drawCircle(points[0].x, points[0].y, stroke.widthPoints / 2f, paint)
            return
        }
        for (i in 1 until points.size) {
            canvas.drawLine(points[i - 1].x, points[i - 1].y, points[i].x, points[i].y, paint)
        }
    }
}
