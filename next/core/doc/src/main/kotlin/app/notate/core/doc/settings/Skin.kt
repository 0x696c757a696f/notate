package app.notate.core.doc.settings

/**
 * A look for the app's own surfaces: bookshelf, settings, toolbars, popups. Pages and ink are never recoloured (a skin must
 * not change what a document looks like), so every skin is light: e-ink shows dark surfaces with ghosting, and black pen
 * ink has to stay readable on the toolbar's own samples.
 *
 * Colours are ARGB. On a black-and-white panel the tinted skins read as a light grey bar; what still tells the skins apart
 * there is the selection colour, the corner radius and the line weight.
 *
 * @property surface background of bars, popups and screens
 * @property ink text, icons and borders on [surface]
 * @property secondary less important text on [surface]
 * @property rule dividers and inactive outlines
 * @property accent fill of the selected or pressed control; text and icons on it are white
 * @property radiusDp corner radius of the selection tile
 * @property borderDp width of popup and field borders
 */
enum class Skin(
    val id: String,
    val surface: Int,
    val ink: Int,
    val secondary: Int,
    val rule: Int,
    val accent: Int,
    val radiusDp: Int,
    val borderDp: Int,
) {
    /** White and black, the e-ink default. */
    PAPER("paper", 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF5F5F5F.toInt(), 0xFF9E9E9E.toInt(), 0xFF000000.toInt(), 10, 2),

    /** Light grey bars, charcoal selection, softer corners. */
    GRAPHITE("graphite", 0xFFEDEDED.toInt(), 0xFF1A1A1A.toInt(), 0xFF555555.toInt(), 0xFF8C8C8C.toInt(), 0xFF333333.toInt(), 14, 1),

    /** Warm paper and brown ink, for colour panels and reading at night with the warm light on. */
    SEPIA("sepia", 0xFFF4ECD8.toInt(), 0xFF2E2114.toInt(), 0xFF5E4A33.toInt(), 0xFF9A8667.toInt(), 0xFF6B4423.toInt(), 12, 2),

    /** Cool drafting-paper blue with navy lines, square-ish like a technical drawing. */
    BLUEPRINT("blueprint", 0xFFE8EEF7.toInt(), 0xFF0B2545.toInt(), 0xFF3E5573.toInt(), 0xFF8497B0.toInt(), 0xFF13315C.toInt(), 4, 2),

    /** Pale green with deep green selection. */
    FOREST("forest", 0xFFE9F1E7.toInt(), 0xFF14291F.toInt(), 0xFF40594B.toInt(), 0xFF86998C.toInt(), 0xFF24553F.toInt(), 16, 2),

    /** Pure black and white, no greys, square corners, heavy lines: the most legible and the fastest to refresh. */
    CONTRAST("contrast", 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0, 3);

    companion object {
        /** WCAG contrast ratio of two opaque colours, 1 (same) to 21 (black on white). */
        fun contrast(a: Int, b: Int): Double {
            val la = luminance(a); val lb = luminance(b)
            return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
        }

        private fun luminance(c: Int): Double {
            fun ch(v: Int): Double {
                val s = v / 255.0
                return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * ch((c shr 16) and 0xFF) + 0.7152 * ch((c shr 8) and 0xFF) + 0.0722 * ch(c and 0xFF)
        }
    }
}
