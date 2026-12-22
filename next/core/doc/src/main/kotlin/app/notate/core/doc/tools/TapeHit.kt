package app.notate.core.doc.tools

import app.notate.core.model.Item
import app.notate.core.model.PenType
import app.notate.core.model.Stroke
import kotlin.math.max

/** Which cover tape a tap touches. */
object TapeHit {
    /**
     * The topmost tape among [items] whose band contains ([x], [y]) (page coordinates), or null. [slopPt] widens the band
     * for a fingertip. Pass only the items near the point (the page's spatial query), not the whole page.
     */
    fun at(items: List<Item>, x: Float, y: Float, slopPt: Float = 0f): Stroke? {
        var best: Stroke? = null
        for (it in items) {
            if (it !is Stroke || it.style.pen != PenType.TAPE) continue
            val r = it.style.widthPt / 2f + slopPt
            if (distanceSq(it.points.xy, x, y) <= r * r && (best == null || it.order > best.order)) best = it
        }
        return best
    }

    private fun distanceSq(xy: FloatArray, x: Float, y: Float): Float {
        val n = xy.size / 2
        if (n == 0) return Float.MAX_VALUE
        if (n == 1) return sq(x - xy[0]) + sq(y - xy[1])
        var best = Float.MAX_VALUE
        for (i in 0 until n - 1) {
            val ax = xy[2 * i]; val ay = xy[2 * i + 1]
            val dx = xy[2 * i + 2] - ax; val dy = xy[2 * i + 3] - ay
            val len = dx * dx + dy * dy
            val t = if (len == 0f) 0f else (((x - ax) * dx + (y - ay) * dy) / len).coerceIn(0f, 1f)
            best = minOf(best, sq(x - (ax + t * dx)) + sq(y - (ay + t * dy)))
        }
        return max(best, 0f)
    }

    private fun sq(v: Float) = v * v
}
