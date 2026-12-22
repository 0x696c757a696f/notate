package app.notate.editor.popup

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import app.notate.core.doc.tools.ToolController
import app.notate.core.model.ToolKind
import app.notate.core.model.Units
import app.notate.editor.toolbar.ToolEdits
import app.notate.editor.ui.dp

/**
 * Thickness of the selected width slot of the pen or highlighter: a sample stroke in the pen's own style and colour that
 * follows the value, and the [WidthControl]. Stays open while the value is adjusted.
 */
class WidthPopup(
    private val host: PopupHost,
    private val anchor: View?,
    private val controller: ToolController,
    private val kind: ToolKind,
    private val xdpi: Float,
) {
    fun show() {
        val ctx = anchor?.context ?: return
        val slots = ToolEdits.slots(controller.state.value, kind)
        val highlighter = kind == ToolKind.HIGHLIGHTER
        val mm = ToolEdits.mm(slots.widthsPt[slots.width.coerceIn(0, slots.widthsPt.size - 1)])
        val color = slots.colors[slots.color.coerceIn(0, slots.colors.size - 1)]
        val content = PopupUi.column(ctx)
        val sample = SampleStrokeView(ctx, slots.pen, color, Units.mm(WidthSteps.snap(mm, highlighter)), xdpi)
        content.addView(LinearLayout(ctx).apply { gravity = Gravity.CENTER; addView(sample) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        content.addView(
            WidthControl(ctx, highlighter, mm, onLive = { sample.setStyle(slots.pen, color, Units.mm(it)) }) {
                sample.setStyle(slots.pen, color, Units.mm(it))
                ToolEdits.setWidthMm(controller, kind, it)
            },
            LinearLayout.LayoutParams(ctx.dp(328), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        host.show(anchor, content)
    }
}
