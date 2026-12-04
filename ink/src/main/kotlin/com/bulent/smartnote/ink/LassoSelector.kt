package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint

/**
 * Kement (lasso) seçimi ve taşıma.
 *
 * Bir çizim, kement poligonunun içinde en az bir noktası varsa ya da poligonun kenarını
 * kesiyorsa seçilir. Böylece kementin içinden geçen uzun bir çizgi, noktaları poligonun dışında
 * kalsa bile yakalanır. Hesap Android çalışma zamanına bağlı değildir; JVM testleriyle doğrulanır.
 */
object LassoSelector {

    fun selectInPolygon(
        strokes: List<Stroke>,
        polygon: List<StrokePoint>,
    ): Set<StrokeId> {
        if (polygon.size < 3) return emptySet()
        return strokes
            .filter { stroke -> isSelected(stroke.points, polygon) }
            .map { it.id }
            .toSet()
    }

    /** Yalnızca [strokeIds] içindeki çizimleri [dx], [dy] kadar kaydırılmış kopyalarıyla değiştirir. */
    fun translate(
        strokes: List<Stroke>,
        strokeIds: Set<StrokeId>,
        dx: Float,
        dy: Float,
    ): List<Stroke> {
        if (strokeIds.isEmpty() || (dx == 0f && dy == 0f)) return strokes
        return strokes.map { stroke ->
            if (stroke.id !in strokeIds) {
                stroke
            } else {
                stroke.copy(
                    points = stroke.points.map { point ->
                        point.copy(x = point.x + dx, y = point.y + dy)
                    },
                )
            }
        }
    }

    /** Işın atma yöntemiyle noktanın poligon içinde olup olmadığı. */
    fun isPointInside(point: StrokePoint, polygon: List<StrokePoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var previous = polygon.last()
        for (current in polygon) {
            val straddles = (current.y > point.y) != (previous.y > point.y)
            if (straddles) {
                val intersectionX = (previous.x - current.x) * (point.y - current.y) /
                    (previous.y - current.y) + current.x
                if (point.x < intersectionX) inside = !inside
            }
            previous = current
        }
        return inside
    }

    private fun isSelected(points: List<StrokePoint>, polygon: List<StrokePoint>): Boolean {
        if (points.isEmpty()) return false
        if (points.any { isPointInside(it, polygon) }) return true
        if (points.size == 1) return false
        for (index in 1 until points.size) {
            if (crossesPolygon(points[index - 1], points[index], polygon)) return true
        }
        return false
    }

    private fun crossesPolygon(
        start: StrokePoint,
        end: StrokePoint,
        polygon: List<StrokePoint>,
    ): Boolean {
        var previous = polygon.last()
        for (current in polygon) {
            if (segmentsIntersect(start, end, previous, current)) return true
            previous = current
        }
        return false
    }

    private fun segmentsIntersect(
        firstStart: StrokePoint,
        firstEnd: StrokePoint,
        secondStart: StrokePoint,
        secondEnd: StrokePoint,
    ): Boolean {
        val d1 = cross(secondStart, secondEnd, firstStart)
        val d2 = cross(secondStart, secondEnd, firstEnd)
        val d3 = cross(firstStart, firstEnd, secondStart)
        val d4 = cross(firstStart, firstEnd, secondEnd)
        if (((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) &&
            ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
        ) {
            return true
        }
        return (d1 == 0f && onSegment(secondStart, secondEnd, firstStart)) ||
            (d2 == 0f && onSegment(secondStart, secondEnd, firstEnd)) ||
            (d3 == 0f && onSegment(firstStart, firstEnd, secondStart)) ||
            (d4 == 0f && onSegment(firstStart, firstEnd, secondEnd))
    }

    private fun onSegment(start: StrokePoint, end: StrokePoint, point: StrokePoint): Boolean =
        point.x in minOf(start.x, end.x)..maxOf(start.x, end.x) &&
            point.y in minOf(start.y, end.y)..maxOf(start.y, end.y)

    private fun cross(a: StrokePoint, b: StrokePoint, c: StrokePoint): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
}
