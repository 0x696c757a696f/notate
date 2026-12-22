package app.notate.editor.select

import android.view.View
import android.widget.LinearLayout
import app.notate.core.model.Units
import app.notate.editor.popup.PopupHost
import app.notate.editor.popup.PopupUi
import app.notate.editor.popup.WidthControl
import app.notate.editor.ui.dp

/** Thickness of the selected strokes and shapes (the same control as the pen's); every committed value is one undo step. */
class SelectionWidthPopup(
    private val host: PopupHost,
    private val anchor: View,
    private val currentMm: Float,
    private val onCommit: (widthPt: Float) -> Unit,
) {
    fun show() {
        val ctx = anchor.context
        val content = PopupUi.column(ctx)
        content.addView(
            WidthControl(ctx, false, currentMm) { onCommit(Units.mm(it)) },
            LinearLayout.LayoutParams(ctx.dp(328), LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        host.show(anchor, content)
    }
}
