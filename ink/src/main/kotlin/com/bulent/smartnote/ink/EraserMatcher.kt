package com.bulent.smartnote.ink

import com.bulent.smartnote.core.model.Stroke
import com.bulent.smartnote.core.model.StrokeId
import com.bulent.smartnote.core.model.StrokePoint

/**
 * Silgi isabet testi.
 *
 * Silgi yolu ile bir çizimin segmentleri arasındaki en kısa mesafe [radiusPx]'ten küçükse çizim
 * silinir. Segmentler karşılaştırıldığı için çizim noktaları seyrek olsa da silginin çizgiyi
 * ortadan kesmesi yeterlidir. Silme çizim düzeyindedir: çizim ya tamamen gider ya kalır. Hesap
 * Android çalışma zamanına bağlı değildir, bu yüzden JVM birim testleriyle doğrulanır.
 */
object EraserMatcher {

    fun hitStrokeIds(
        strokes: List<Stroke>,
        path: List<StrokePoint>,
        radiusPx: Float,
    ): Set<StrokeId> {
        if (path.isEmpty() || radiusPx <= 0f) return emptySet()
        val radiusSq = radiusPx * radiusPx
        return strokes
            .filter { stroke -> touches(stroke.points, path, radiusSq) }
            .map { it.id }
            .toSet()
    }

    /** Tek noktanın yola en kısa kare uzaklığı; yol tek noktaysa nokta uzaklığı. */
    fun distanceSqToPath(point: StrokePoint, path: List<StrokePoint>): Float {
        if (path.isEmpty()) return Float.MAX_VALUE
        if (path.size == 1) return squaredDistance(point, path[0])
        var best = Float.MAX_VALUE
        for (index in 1 until path.size) {
            val candidate = distanceSqToSegment(point, path[index - 1], path[index])
            if (candidate < best) best = candidate
        }
        return best
    }

    private fun touches(
        points: List<StrokePoint>,
        path: List<StrokePoint>,
        radiusSq: Float,
    ): Boolean {
        if (points.isEmpty()) return false
        if (points.size == 1) {
            return if (path.size == 1) {
                squaredDistance(points[0], path[0]) <= radiusSq
            } else {
                distanceSqToPath(points[0], path) <= radiusSq
            }
        }
        if (path.size == 1) {
            return (1 until points.size).any { index ->
                distanceSqToSegment(path[0], points[index - 1], points[index]) <= radiusSq
            }
        }
        for (strokeIndex in 1 until points.size) {
            for (pathIndex in 1 until path.size) {
                val distance = distanceSqBetweenSegments(
                    points[strokeIndex - 1],
                    points[strokeIndex],
                    path[pathIndex - 1],
                    path[pathIndex],
                )
                if (distance <= radiusSq) return true
            }
        }
        return false
    }

    private fun distanceSqBetweenSegments(
        firstStart: StrokePoint,
        firstEnd: StrokePoint,
        secondStart: StrokePoint,
        secondEnd: StrokePoint,
    ): Float {
        if (segmentsIntersect(firstStart, firstEnd, secondStart, secondEnd)) return 0f
        return minOf(
            distanceSqToSegment(firstStart, secondStart, secondEnd),
            distanceSqToSegment(firstEnd, secondStart, secondEnd),
            distanceSqToSegment(secondStart, firstStart, firstEnd),
            distanceSqToSegment(secondEnd, firstStart, firstEnd),
        )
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

    /** `point`un `start`–`end` doğru parçasının üzerinde olup olmadığı (doğrusal varsayımıyla). */
    private fun onSegment(start: StrokePoint, end: StrokePoint, point: StrokePoint): Boolean =
        point.x in minOf(start.x, end.x)..maxOf(start.x, end.x) &&
            point.y in minOf(start.y, end.y)..maxOf(start.y, end.y)

    /** (b - a) × (c - a) çapraz çarpımı. */
    private fun cross(a: StrokePoint, b: StrokePoint, c: StrokePoint): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun distanceSqToSegment(
        point: StrokePoint,
        start: StrokePoint,
        end: StrokePoint,
    ): Float {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val lengthSq = dx * dx + dy * dy
        if (lengthSq == 0f) return squaredDistance(point, start)
        val projection =
            (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSq).coerceIn(0f, 1f)
        val closestX = start.x + projection * dx
        val closestY = start.y + projection * dy
        val diffX = point.x - closestX
        val diffY = point.y - closestY
        return diffX * diffX + diffY * diffY
    }

    private fun squaredDistance(first: StrokePoint, second: StrokePoint): Float {
        val dx = first.x - second.x
        val dy = first.y - second.y
        return dx * dx + dy * dy
    }
}
