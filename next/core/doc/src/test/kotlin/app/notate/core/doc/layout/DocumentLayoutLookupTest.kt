package app.notate.core.doc.layout

import app.notate.core.geometry.Rect
import app.notate.core.model.Background
import app.notate.core.model.PageId
import app.notate.core.model.PageInfo
import app.notate.core.model.PageLayoutMode
import app.notate.core.model.PaperPattern
import kotlin.random.Random
import org.junit.Test
import org.junit.Assert.assertEquals

/** The binary-search lookups answer exactly what a walk over every page answers. */
class DocumentLayoutLookupTest {
    private fun pages(rnd: Random, n: Int) = List(n) { i ->
        PageInfo(PageId(i + 1L), i.toDouble(), 300f + rnd.nextInt(5) * 100f, 200f + rnd.nextInt(8) * 150f, Background.Paper(PaperPattern.BLANK, 0f), 0, 0)
    }

    private fun slowVisible(l: DocumentLayout, r: Rect) = (0 until l.pageCount).filter { l.frameAt(it).intersects(r) }.map(l::pageIdAt)

    private fun slowAt(l: DocumentLayout, x: Float, y: Float) = (0 until l.pageCount).firstOrNull { l.frameAt(it).contains(x, y) }?.let(l::pageIdAt)

    private fun slowNearest(l: DocumentLayout, x: Float, y: Float): Int {
        var best = -1
        var bestD = Float.MAX_VALUE
        for (i in 0 until l.pageCount) {
            val f = l.frameAt(i)
            val dx = if (x < f.l) f.l - x else if (x > f.r) x - f.r else 0f
            val dy = if (y < f.t) f.t - y else if (y > f.b) y - f.b else 0f
            val d = dx * dx + dy * dy
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    @Test fun lookupsMatchAFullWalk() {
        val rnd = Random(7)
        for (mode in PageLayoutMode.entries) for (n in listOf(0, 1, 2, 7, 60)) {
            val l = DocumentLayout(pages(rnd, n), mode)
            val w = l.maxWidth + 400f
            val h = l.totalHeight + 400f
            // Random points, plus points exactly on page edges and in the gaps.
            val xs = ArrayList<Float>()
            val ys = ArrayList<Float>()
            repeat(300) { xs.add(rnd.nextFloat() * w - 200f); ys.add(rnd.nextFloat() * h - 200f) }
            for (i in 0 until l.pageCount) {
                val f = l.frameAt(i)
                for (x in listOf(f.l, f.r, f.r + 8f)) for (y in listOf(f.t, f.b, f.b + 8f)) { xs.add(x); ys.add(y) }
            }
            for (k in xs.indices) {
                val x = xs[k]
                val y = ys[k]
                assertEquals("pageAt $mode n=$n ($x, $y)", slowAt(l, x, y), l.pageAt(x, y))
                assertEquals("nearestIndex $mode n=$n ($x, $y)", slowNearest(l, x, y), l.nearestIndex(x, y))
                val r = Rect(x, y, x + rnd.nextFloat() * 900f, y + rnd.nextFloat() * 1400f)
                assertEquals("visiblePages $mode n=$n $r", slowVisible(l, r), l.visiblePages(r))
                assertEquals("visiblePages (empty) $mode n=$n", slowVisible(l, Rect(x, y, x, y)), l.visiblePages(Rect(x, y, x, y)))
            }
        }
    }
}
