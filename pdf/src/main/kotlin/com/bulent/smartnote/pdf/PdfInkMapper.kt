package com.bulent.smartnote.pdf

import com.bulent.smartnote.core.model.BrushPreset
import com.bulent.smartnote.core.model.LayerId
import com.bulent.smartnote.core.model.PageId
import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint

/**
 * Ekran koordinatları (piksel) ile PDF sayfa koordinatları (punto) arasındaki dönüşüm.
 *
 * Çizim yüzeyi sayfayı birebir kapladığı için dönüşüm tek ölçeklidir: `x_punto = x_px /
 * canvasWidthPx * pageWidthPoints`. Kalem kalınlığı da aynı ölçekle punto'ya çevrilir.
 */
object PdfInkMapper {

    fun toPageStroke(
        stroke: Stroke,
        page: PdfPageSize,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        density: Float,
    ): PdfAnnotationStroke {
        require(canvasWidthPx > 0f && canvasHeightPx > 0f) { "Tuval boyutu pozitif olmalı" }
        require(density > 0f) { "Yoğunluk pozitif olmalı" }
        val scaleX = page.widthPoints / canvasWidthPx
        val scaleY = page.heightPoints / canvasHeightPx
        return PdfAnnotationStroke(
            points = stroke.points.map { point ->
                StrokePoint(
                    x = point.x * scaleX,
                    y = point.y * scaleY,
                    pressure = point.pressure,
                    tiltX = point.tiltX,
                    tiltY = point.tiltY,
                    t = point.t,
                )
            },
            colorArgb = stroke.colorArgb,
            // Stroke.widthPx dp birimindedir; InkSurface çizerken yoğunlukla çarpar.
            widthPoints = stroke.widthPx * density * scaleX,
            opacity = stroke.opacity,
        )
    }

    fun toDisplayStroke(
        annotation: PdfAnnotationStroke,
        page: PdfPageSize,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        pageId: PageId,
        layerId: LayerId,
        z: Int,
        density: Float,
    ): Stroke {
        require(canvasWidthPx > 0f && canvasHeightPx > 0f) { "Tuval boyutu pozitif olmalı" }
        require(density > 0f) { "Yoğunluk pozitif olmalı" }
        val scaleX = canvasWidthPx / page.widthPoints
        val scaleY = canvasHeightPx / page.heightPoints
        return Stroke(
            id = StrokeId.of("pdf-stroke-$z"),
            pageId = pageId,
            layerId = layerId,
            tool = BrushPreset.ballpoint().tool,
            colorArgb = annotation.colorArgb,
            widthPx = annotation.widthPoints * scaleX / density,
            points = annotation.points.map { point ->
                StrokePoint(
                    x = point.x * scaleX,
                    y = point.y * scaleY,
                    pressure = point.pressure,
                    tiltX = point.tiltX,
                    tiltY = point.tiltY,
                    t = point.t,
                )
            },
            z = z,
            opacity = annotation.opacity,
        )
    }
}
