package app.notate.editor.ui

import app.notate.core.doc.settings.Skin
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View

/** Converts dp to px for this view's density. */
fun View.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

/** Colours of the e-ink UI (04 §10). */
/**
 * Colours of the editor's own surfaces (bars, popups, overlays), taken from the chosen [Skin]. Pages and the ink on them
 * never use these. Views read them when they are built, so a new skin shows the next time the editor opens.
 */
object Ink {
    /** Set by the app at startup and whenever the setting changes. Main thread. */
    @Volatile var skin: Skin = Skin.PAPER

    /** Text, icons and borders. */
    val BLACK: Int get() = skin.ink
    /** Background of bars and popups. */
    val WHITE: Int get() = skin.surface
    const val DISABLED = 0x61000000
    /** Dividers and inactive outlines. */
    val GRAY: Int get() = skin.rule
    val SECONDARY: Int get() = skin.secondary
    /** Fill of a selected or pressed control; what sits on it is drawn in [ON_ACCENT]. */
    val ACCENT: Int get() = skin.accent
    const val ON_ACCENT = Color.WHITE
    val radiusDp: Int get() = skin.radiusDp
    val borderDp: Int get() = skin.borderDp
}

/** Transparent normally, black while pressed or selected (inverted button, no ripple, no animation). */
fun invertingBackground(): StateListDrawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(Ink.ACCENT))
    addState(intArrayOf(android.R.attr.state_selected), ColorDrawable(Ink.ACCENT))
    addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
}

/** White box with a 2 dp black border, used by every popup. */
fun popupBackground(context: Context): GradientDrawable = GradientDrawable().apply {
    setColor(Ink.WHITE)
    setStroke(context.dp(Ink.borderDp), Ink.BLACK)
}
