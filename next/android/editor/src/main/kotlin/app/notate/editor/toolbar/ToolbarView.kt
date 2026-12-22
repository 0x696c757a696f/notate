package app.notate.editor.toolbar

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.notate.core.doc.settings.ToolbarSize
import app.notate.core.doc.settings.ToolbarTool
import app.notate.core.doc.tools.ToolController
import app.notate.core.doc.tools.ToolState
import app.notate.core.ink.guide.GuideKind
import app.notate.core.model.Capability
import app.notate.core.model.EraserMode
import app.notate.core.model.LassoMode
import app.notate.core.model.ShapeKind
import app.notate.core.model.ToolKind
import app.notate.editor.R
import app.notate.editor.popup.ColorPalettePopup
import app.notate.editor.popup.MoreMenu
import app.notate.editor.popup.MenuEntry
import app.notate.editor.popup.PenSettingsPopup
import app.notate.editor.popup.PopupHost
import app.notate.editor.popup.WidthPopup
import app.notate.editor.ui.Ink
import app.notate.editor.ui.Tooltip
import app.notate.editor.ui.dp

/** What the toolbar asks of its window. */
interface ToolbarActions {
    fun onUndo()
    fun onRedo()
    fun onPages()
    fun onSplit(anchor: android.view.View)
    fun onMore(anchor: View)

    /** The ruler / protractor button changed what the focused pane shows: [kind] null = hidden. */
    fun onGuideChanged(kind: GuideKind?) {}

    /** The Zoom button was pressed: open ([on]) or close the zoom window of the focused pane. Returns why it cannot be opened, or null. */
    fun onZoomToggled(on: Boolean): String? = null

    /** The Image button was tapped: pick a picture and place it on the page. */
    fun onInsertImage() {}

    /** Eraser options, Clear page (already confirmed): remove everything written on the page in view. Undoable. */
    fun onClearPage() {}

    /** The toolbar's picture changed (tool switch, selection): the window may refresh its area. */
    fun onToolbarChanged() {}
}

/**
 * The tool bar, two rows like GoodNotes: tools on the left and Undo / Redo / Pages / Split / More on the right of the first
 * row, and the options of the active tool (colours, widths, modes) on a row of their own below. With the options squeezed
 * between the tools and the actions of one row, a portrait screen left them about 230 dp: the width slots were scrolled out
 * of sight. The tools scroll sideways if there are more than fit. Everything reads and writes the shared [ToolController].
 * Main thread only.
 */
class ToolbarView(
    context: Context,
    private val controller: ToolController,
    private val popups: PopupHost,
    private val xdpi: Float,
    private val actions: ToolbarActions,
) : LinearLayout(context) {
    private class Def(val kind: ToolKind?, val cap: Capability, val button: ToolButton, val hidable: ToolbarTool? = null)

    private val tools = ArrayList<Def>()
    private val groupDividers = ArrayList<View>()
    private val rowDivider = View(context).apply { setBackgroundColor(Ink.GRAY) }
    private val middle = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val leftGroup: LinearLayout
    private val rightGroup: LinearLayout
    private val hScroll: HorizontalScrollView
    private val topRow = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val toolScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; overScrollMode = OVER_SCROLL_NEVER }
    private val vScroll: ScrollView
    private val vBox = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }

    /** Left-side vertical layout (landscape, Settings → Toolbar position); a 64 dp wide column instead of the 52 dp top row. */
    var vertical: Boolean = false
        set(v) {
            if (field == v && childCount > 0) return
            field = v
            applyOrientation()
        }
    private val undo: ToolButton
    private val redo: ToolButton
    private val pages: ToolButton
    private val split: ToolButton
    private val more: ToolButton
    private val rulerDef: Def
    private val zoomDef: Def
    private var zoomOn = false
    private var zoomReason: String? = null
    private var guide: GuideKind? = null
    private var lastGuide = GuideKind.RULER
    private var caps: Set<Capability> = Capability.entries.toSet()

    /** Whether the page in view has a grid that Snap to grid can use (plain paper greys the button). */
    var gridAvailable: Boolean = true
        set(v) {
            if (field == v) return
            field = v
            render(controller.baseState(), force = true)
        }
    private var size = ToolbarSize.REGULAR

    /** The bar's button size and which hidable tools show (Settings → Toolbar); a hidden tool is gone, not greyed. */
    fun applyLook(size: ToolbarSize, shown: Set<ToolbarTool>) {
        this.size = size
        for (d in tools) {
            d.hidable?.let { d.button.visibility = if (it in shown) VISIBLE else GONE }
            d.button.resize(size.buttonDp)
        }
        listOf(undo, redo, pages, split, more).forEach { it.resize(size.buttonDp) }
        applyOrientation()
        requestLayout()
    }

    private var capReason: String = context.getString(R.string.unavailable_here)
    private var last: ToolState? = null

    init {
        val left = LinearLayout(context).apply { orientation = HORIZONTAL }
        leftGroup = left
        fun tool(kind: ToolKind?, cap: Capability, icon: Int, label: Int, hidable: ToolbarTool? = null, toggle: (() -> Unit)? = null): Def {
            val name = context.getString(label)
            val b = ToolButton(context, icon, name).onClick {
                if (toggle != null) {
                    toggle()
                } else if (kind == null) {
                    setGuide(if (guide == null) lastGuide else null, notify = true)
                } else if (kind == ToolKind.IMAGE) {
                    actions.onInsertImage()          // a one-shot action, not a mode
                } else {
                    controller.select(kind)
                }
            }
            return Def(kind, cap, b, hidable).also { tools.add(it); left.addView(b) }
        }
        // Groups as in GoodNotes: select | write | insert | view. A thin grey rule between them.
        fun group() = View(context).apply { setBackgroundColor(Ink.GRAY) }.also { groupDividers.add(it); left.addView(it) }
        tool(ToolKind.LASSO, Capability.LASSO, R.drawable.ic_highlight_alt, R.string.tool_lasso, ToolbarTool.LASSO)
        group()
        tool(ToolKind.PEN, Capability.PEN, R.drawable.ic_pen, R.string.tool_pen)
        tool(ToolKind.HIGHLIGHTER, Capability.HIGHLIGHTER, R.drawable.ic_border_color, R.string.tool_highlighter, ToolbarTool.HIGHLIGHTER)
        tool(ToolKind.ERASER, Capability.ERASER, R.drawable.ic_eraser, R.string.tool_eraser)
        tool(ToolKind.TAPE, Capability.TAPE, R.drawable.ic_tape, R.string.tool_tape, ToolbarTool.TAPE)
        group()
        tool(ToolKind.SHAPE, Capability.SHAPES, R.drawable.ic_category, R.string.tool_shapes, ToolbarTool.SHAPE)
        tool(ToolKind.TEXT, Capability.TEXT, R.drawable.ic_text_fields, R.string.tool_text, ToolbarTool.TEXT)
        tool(ToolKind.IMAGE, Capability.IMAGE, R.drawable.ic_image, R.string.tool_image, ToolbarTool.IMAGE)
        tool(ToolKind.INSERT_SPACE, Capability.INSERT_SPACE, R.drawable.ic_vertical_align_center, R.string.tool_insert_space, ToolbarTool.INSERT_SPACE)
        group()
        rulerDef = tool(null, Capability.RULER, R.drawable.ic_straighten, R.string.tool_ruler, ToolbarTool.RULER)
        rulerDef.button.onLongClick {
            MoreMenu(
                popups, rulerDef.button,
                listOf(
                    MenuEntry(context.getString(R.string.tool_ruler)) { setGuide(GuideKind.RULER, notify = true) },
                    MenuEntry(context.getString(R.string.tool_protractor)) { setGuide(GuideKind.PROTRACTOR, notify = true) },
                ),
            ).show()
        }
        zoomDef = tool(null, Capability.ZOOM_WINDOW, R.drawable.ic_search, R.string.tool_zoom, ToolbarTool.ZOOM) { toggleZoom() }
        tool(ToolKind.HAND, Capability.HAND, R.drawable.ic_pan_tool, R.string.tool_hand, ToolbarTool.HAND)
        hScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
        }
        vScroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
        }

        val right = LinearLayout(context).apply { orientation = HORIZONTAL }
        rightGroup = right
        undo = ToolButton(context, R.drawable.ic_undo, context.getString(R.string.action_undo)).onClick { actions.onUndo() }
        redo = ToolButton(context, R.drawable.ic_redo, context.getString(R.string.action_redo)).onClick { actions.onRedo() }
        pages = ToolButton(context, R.drawable.ic_grid_view, context.getString(R.string.action_pages)).onClick { actions.onPages() }
        split = ToolButton(context, R.drawable.ic_view_column, context.getString(R.string.action_split)).onClick { actions.onSplit(split) }
        more = ToolButton(context, R.drawable.ic_more_horiz, context.getString(R.string.action_more)).onClick { actions.onMore(more) }
        undo.reason = context.getString(R.string.nothing_to_undo)
        redo.reason = context.getString(R.string.nothing_to_redo)
        listOf(undo, redo, pages, split, more).forEach { right.addView(it) }
        applyOrientation()
        render(controller.baseState())
    }

    private fun applyOrientation() {
        val v = vertical
        removeAllViews()
        vBox.removeAllViews()
        hScroll.removeAllViews()
        vScroll.removeAllViews()
        topRow.removeAllViews()
        toolScroll.removeAllViews()
        (middle.parent as? android.view.ViewGroup)?.removeView(middle)
        orientation = VERTICAL
        gravity = if (v) Gravity.CENTER_HORIZONTAL else Gravity.NO_GRAVITY
        leftGroup.orientation = if (v) VERTICAL else HORIZONTAL
        rightGroup.orientation = if (v) VERTICAL else HORIZONTAL
        middle.orientation = if (v) VERTICAL else HORIZONTAL
        middle.gravity = if (v) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
        middle.setPadding(if (v) 0 else dp(8), 0, if (v) 0 else dp(8), 0)
        leftGroup.gravity = if (v) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
        for (d in groupDividers) {
            d.layoutParams = LayoutParams(dp(if (v) 28 else 1), dp(if (v) 1 else 28)).apply {
                if (v) { topMargin = dp(4); bottomMargin = dp(4) } else { leftMargin = dp(6); rightMargin = dp(6) }
            }
        }
        background = LayerDrawable(arrayOf(ColorDrawable(Color.WHITE), GradientDrawable().apply { setColor(Color.BLACK) })).also {
            if (v) it.setLayerInset(1, dp(size.verticalBarDp - 1), 0, 0, 0) else it.setLayerInset(1, 0, dp(size.barDp + OPTIONS_DP - 1), 0, 0)
        }
        if (v) {
            // One scrolling column: tools, options of the active tool, actions.
            vBox.addView(leftGroup)
            vBox.addView(middle, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            vBox.addView(rightGroup)
            vScroll.addView(vBox)
            addView(vScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        } else {
            toolScroll.addView(leftGroup)
            topRow.addView(toolScroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
            topRow.addView(rightGroup)
            addView(topRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(size.barDp) - dp(1)))
            addView(rowDivider, LayoutParams(LayoutParams.MATCH_PARENT, dp(1)).apply { leftMargin = dp(12); rightMargin = dp(12) })
            hScroll.addView(middle, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
            addView(hScroll, LayoutParams(LayoutParams.MATCH_PARENT, dp(OPTIONS_DP)))
        }
        if (last != null) render(last!!, force = true)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (vertical) super.onMeasure(MeasureSpec.makeMeasureSpec(dp(size.verticalBarDp), MeasureSpec.EXACTLY), heightMeasureSpec)
        else super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(size.barDp + OPTIONS_DP), MeasureSpec.EXACTLY))
    }

    /** Greys out what the focused pane cannot do; if the active tool became unavailable the pen is selected. */
    fun bind(capabilities: Set<Capability>, unavailableReason: String = context.getString(R.string.unavailable_here)) {
        caps = capabilities
        capReason = unavailableReason
        for (d in tools) d.button.reason = if (d.cap in caps) null else capReason
        pages.reason = if (Capability.PAGES in caps) null else capReason
        val active = controller.baseState().active
        val def = tools.firstOrNull { it.kind == active }
        if (def != null && def.cap !in caps && Capability.PEN in caps) controller.select(ToolKind.PEN)
        if (zoomOn && Capability.ZOOM_WINDOW !in caps) zoomOn = false
        applyZoomReason()
        render(controller.baseState(), force = true)
    }

    private fun toggleZoom() {
        val want = !zoomOn
        val why = actions.onZoomToggled(want)
        if (why != null) {
            Tooltip.show(zoomDef.button, why)
            return
        }
        setZoomOn(want)
    }

    /** The focused pane's zoom window is open (or not): the Zoom button shows it. */
    fun setZoomOn(on: Boolean) {
        if (zoomOn == on) return
        zoomOn = on
        last?.let { render(it, force = true) }
    }

    /** Greys the Zoom button with [reason] (e.g. the page in view is a whiteboard); null makes it available again. */
    fun setZoomBlocked(reason: String?) {
        zoomReason = reason
        applyZoomReason()
    }

    private fun applyZoomReason() {
        zoomDef.button.reason = if (zoomDef.cap !in caps) capReason else zoomReason
    }

    /** Shows which guide the focused pane has up ([kind] null = none) without telling the window. */
    fun showGuide(kind: GuideKind?) = setGuide(kind, notify = false)

    private fun setGuide(kind: GuideKind?, notify: Boolean) {
        if (kind != null) lastGuide = kind
        val changed = guide != kind
        guide = kind
        rulerDef.button.setImageResource(if (lastGuide == GuideKind.PROTRACTOR) R.drawable.ic_protractor else R.drawable.ic_straighten)
        rulerDef.button.contentDescription = context.getString(if (lastGuide == GuideKind.PROTRACTOR) R.string.tool_protractor else R.string.tool_ruler)
        if (notify && changed) actions.onGuideChanged(kind)
        last?.let { render(it, force = true) }
    }

    /** Undo / Redo follow the focused pane's history. */
    fun setUndoRedo(canUndo: Boolean, canRedo: Boolean) {
        undo.reason = if (canUndo) null else context.getString(R.string.nothing_to_undo)
        redo.reason = if (canRedo) null else context.getString(R.string.nothing_to_redo)
    }

    fun toolButton(kind: ToolKind): ToolButton? = tools.firstOrNull { it.kind == kind }?.button

    /** Shows [state]: selected tool and the options of that tool. */
    fun render(state: ToolState, force: Boolean = false) {
        if (!force && state == last) return
        last = state
        for (d in tools) d.button.isSelected = if (d === zoomDef) zoomOn else if (d.kind == null) guide != null else d.kind == state.active
        middle.removeAllViews()
        val o = ToolbarOptions(context, middle, controller, popups, xdpi, gridAvailable) { actions.onClearPage() }
        when (state.active) {
            ToolKind.PEN -> o.penOptions(state, ToolKind.PEN)
            ToolKind.HIGHLIGHTER -> o.penOptions(state, ToolKind.HIGHLIGHTER)
            ToolKind.ERASER -> o.eraserOptions(state)
            ToolKind.SHAPE -> o.shapeOptions(state)
            ToolKind.LASSO -> o.lassoOptions(state)
            ToolKind.TEXT -> o.textOptions(state)
            else -> Unit
        }
        actions.onToolbarChanged()
    }

    companion object {
        const val HEIGHT_DP = 52

        /** Height of the options row under the tools. */
        const val OPTIONS_DP = 48
        const val WIDTH_DP = 64
    }
}

/** Builds the middle section for one tool into [row]. */
internal class ToolbarOptions(
    private val context: Context,
    private val row: LinearLayout,
    private val controller: ToolController,
    private val popups: PopupHost,
    private val xdpi: Float,
    private val gridAvailable: Boolean = true,
    private val onClearPage: () -> Unit = {},
) {
    private fun divider() {
        val v = row.orientation == LinearLayout.VERTICAL
        row.addView(View(context).apply { setBackgroundColor(Ink.GRAY) }, LinearLayout.LayoutParams(context.dp(if (v) 24 else 1), context.dp(if (v) 1 else 24)).apply {
            if (v) { topMargin = context.dp(4); bottomMargin = context.dp(4) } else { leftMargin = context.dp(4); rightMargin = context.dp(4) }
        })
    }

    fun penOptions(s: ToolState, kind: ToolKind) {
        val slots = ToolEdits.slots(s, kind)
        if (kind == ToolKind.PEN) {
            lateinit var b: ToolButton
            b = ToolButton(context, R.drawable.ic_tune, context.getString(R.string.pen_settings)).onClick {
                PenSettingsPopup(popups, b, controller, xdpi).show()
            }
            row.addView(b)
            divider()
        }
        slots.colors.forEachIndexed { i, c ->
            lateinit var v: ColorSlot
            v = ColorSlot(context, c, i == slots.color, context.getString(R.string.color_slot, i + 1), { ToolEdits.selectColor(controller, kind, i) }) {
                val alpha = if (kind == ToolKind.HIGHLIGHTER) 0x80 else 0xFF
                ColorPalettePopup(popups, v, c, alpha) { argb -> ToolEdits.setColor(controller, kind, argb) }.show()
            }
            row.addView(v)
        }
        divider()
        slots.widthsPt.forEachIndexed { i, w ->
            val mm = ToolEdits.mm(w)
            val dia = if (kind == ToolKind.HIGHLIGHTER) mm * 2.5f else 3f + mm * 10f
            lateinit var v: WidthSlot
            v = WidthSlot(context, dia.coerceIn(3f, 20f), i == slots.width, context.getString(R.string.width_slot, i + 1), {
                ToolEdits.selectWidth(controller, kind, i)
            }, { WidthPopup(popups, v, controller, kind, xdpi).show() }, app.notate.editor.popup.WidthSteps.short(mm))
            row.addView(v)
        }
        if (kind == ToolKind.HIGHLIGHTER) {
            divider()
            row.addView(
                ToolButton(context, R.drawable.ic_horizontal_rule, context.getString(R.string.highlighter_straight)).onClick {
                    controller.update { it.copy(highlighterStraight = !it.highlighterStraight) }
                }.also { it.isSelected = s.highlighterStraight },
            )
        }
    }

    fun eraserOptions(s: ToolState) {
        fun mode(m: EraserMode, icon: Int, label: Int) {
            row.addView(ToolButton(context, icon, context.getString(label)).onClick { controller.update { it.copy(eraserMode = m) } }.also {
                it.isSelected = s.eraserMode == m
            })
        }
        mode(EraserMode.PARTIAL, R.drawable.ic_content_cut, R.string.eraser_partial)
        mode(EraserMode.STROKE, R.drawable.ic_delete, R.string.eraser_stroke)
        mode(EraserMode.LASSO, R.drawable.ic_gesture, R.string.eraser_lasso)
        divider()
        s.eraserSizesDp.forEachIndexed { i, dpSize ->
            row.addView(
                WidthSlot(context, (dpSize * 0.32f).coerceIn(3f, 20f), i == s.eraserSize, context.getString(R.string.eraser_size, i + 1), {
                    controller.update { it.copy(eraserSize = i) }
                }, null),
            )
        }
        divider()
        row.addView(
            ToolButton(context, R.drawable.ic_layers, context.getString(R.string.eraser_highlighter_only)).onClick {
                controller.update { it.copy(eraseHighlighterOnly = !it.eraseHighlighterOnly) }
            }.also { it.isSelected = s.eraseHighlighterOnly },
        )
        row.addView(
            ToolButton(context, R.drawable.ic_keyboard_return, context.getString(R.string.eraser_auto_return)).onClick {
                controller.update { it.copy(eraserAutoReturn = !it.eraserAutoReturn) }
            }.also { it.isSelected = s.eraserAutoReturn },
        )
        divider()
        // Two taps: the button only opens a one-line menu, so a slip of the finger cannot empty a page.
        lateinit var clear: ToolButton
        clear = ToolButton(context, R.drawable.ic_clear_page, context.getString(R.string.clear_page)).onClick {
            MoreMenu(popups, clear, listOf(MenuEntry(context.getString(R.string.clear_page_confirm)) { onClearPage() })).show()
        }
        row.addView(clear)
    }

    fun shapeOptions(s: ToolState) {
        fun kind(k: ShapeKind, icon: Int, label: Int, selected: Boolean): ToolButton {
            val b = ToolButton(context, icon, context.getString(label)).onClick { controller.update { it.copy(shapeKind = k) } }
            b.isSelected = selected
            row.addView(b)
            return b
        }
        kind(ShapeKind.LINE, R.drawable.ic_horizontal_rule, R.string.shape_line, s.shapeKind == ShapeKind.LINE)
        kind(ShapeKind.ARROW, R.drawable.ic_north_east, R.string.shape_arrow, s.shapeKind == ShapeKind.ARROW)
        kind(ShapeKind.RECT, R.drawable.ic_crop_square, R.string.shape_rect, s.shapeKind == ShapeKind.RECT)
        kind(ShapeKind.ELLIPSE, R.drawable.ic_radio_button_unchecked, R.string.shape_ellipse, s.shapeKind == ShapeKind.ELLIPSE)
        lateinit var pb: ToolButton
        pb = kind(ShapeKind.POLYGON, R.drawable.ic_pentagon, R.string.shape_polygon, s.shapeKind == ShapeKind.POLYGON)
        pb.onLongClick {
            MoreMenu(
                popups, pb,
                (3..8).map { n ->
                    MenuEntry(context.getString(R.string.polygon_sides, n)) {
                        controller.update { it.copy(shapeKind = ShapeKind.POLYGON, polygonSides = n) }
                    }
                },
            ).show()
        }
        val axes = s.shapeKind == ShapeKind.AXES_2D || s.shapeKind == ShapeKind.AXES_Q1
        lateinit var ab: ToolButton
        ab = ToolButton(context, R.drawable.ic_show_chart, context.getString(R.string.shape_axes)).onClick {
            controller.update { if (axes) it else it.copy(shapeKind = ShapeKind.AXES_2D) }
        }.onLongClick {
            MoreMenu(
                popups, ab,
                listOf(
                    MenuEntry(context.getString(R.string.axes_2d)) { controller.update { it.copy(shapeKind = ShapeKind.AXES_2D) } },
                    MenuEntry(context.getString(R.string.axes_q1)) { controller.update { it.copy(shapeKind = ShapeKind.AXES_Q1) } },
                ),
            ).show()
        }
        ab.isSelected = axes
        row.addView(ab)
        divider()
        row.addView(
            ToolButton(context, R.drawable.ic_shape_fill, context.getString(R.string.shape_fill)).onClick {
                controller.update { it.copy(shapeFill = !it.shapeFill) }
            }.also { it.isSelected = s.shapeFill },
        )
        row.addView(
            ToolButton(context, R.drawable.ic_grid_on, context.getString(R.string.snap_to_grid)).onClick {
                controller.update { it.copy(snapToGrid = !it.snapToGrid) }
            }.also {
                it.isSelected = s.snapToGrid && gridAvailable
                it.reason = if (gridAvailable) null else context.getString(R.string.snap_unavailable)
            },
        )
    }

    fun lassoOptions(s: ToolState) {
        row.addView(ToolButton(context, R.drawable.ic_gesture, context.getString(R.string.lasso_freeform)).onClick {
            controller.update { it.copy(lassoMode = LassoMode.FREEFORM) }
        }.also { it.isSelected = s.lassoMode == LassoMode.FREEFORM })
        row.addView(ToolButton(context, R.drawable.ic_crop_square, context.getString(R.string.lasso_rectangle)).onClick {
            controller.update { it.copy(lassoMode = LassoMode.RECTANGLE) }
        }.also { it.isSelected = s.lassoMode == LassoMode.RECTANGLE })
    }

    fun textOptions(s: ToolState) {
        row.addView(ToolButton(context, R.drawable.ic_remove, context.getString(R.string.text_smaller)).onClick {
            controller.update { it.copy(textSizePt = stepSize(it.textSizePt, -1)) }
        })
        row.addView(TextView(context).apply {
            text = s.textSizePt.toInt().toString()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
            minWidth = context.dp(36)
        })
        row.addView(ToolButton(context, R.drawable.ic_add, context.getString(R.string.text_larger)).onClick {
            controller.update { it.copy(textSizePt = stepSize(it.textSizePt, 1)) }
        })
        row.addView(ToolButton(context, R.drawable.ic_format_bold, context.getString(R.string.text_bold)).onClick {
            controller.update { it.copy(textBold = !it.textBold) }
        }.also { it.isSelected = s.textBold })
        fun align(a: app.notate.core.model.TextAlign, icon: Int, label: Int) {
            row.addView(ToolButton(context, icon, context.getString(label)).onClick { controller.update { it.copy(textAlign = a) } }.also { it.isSelected = s.textAlign == a })
        }
        align(app.notate.core.model.TextAlign.LEFT, R.drawable.ic_format_align_left, R.string.text_align_left)
        align(app.notate.core.model.TextAlign.CENTER, R.drawable.ic_format_align_center, R.string.text_align_center)
        align(app.notate.core.model.TextAlign.RIGHT, R.drawable.ic_format_align_right, R.string.text_align_right)
        divider()
        lateinit var v: ColorSlot
        v = ColorSlot(context, s.textColor, true, context.getString(R.string.text_color), {}) {
            ColorPalettePopup(popups, v, s.textColor) { argb -> controller.update { it.copy(textColor = argb) } }.show()
        }
        row.addView(v)
    }

    private fun stepSize(cur: Float, dir: Int): Float {
        val i = TEXT_SIZES.indexOfFirst { it >= cur }.let { if (it < 0) TEXT_SIZES.size - 1 else it }
        val next = when {
            dir < 0 -> if (TEXT_SIZES[i] < cur) i else i - 1
            else -> if (TEXT_SIZES[i] > cur) i else i + 1
        }
        return TEXT_SIZES[next.coerceIn(0, TEXT_SIZES.size - 1)]
    }

    private companion object {
        val TEXT_SIZES = listOf(8f, 10f, 12f, 14f, 16f, 18f, 20f, 24f, 28f, 32f, 40f, 48f, 64f)
    }
}
