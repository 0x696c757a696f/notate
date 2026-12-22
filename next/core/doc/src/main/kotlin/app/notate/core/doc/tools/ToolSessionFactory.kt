package app.notate.core.doc.tools

import app.notate.core.model.EraserMode
import app.notate.core.model.ToolKind
import app.notate.core.model.ToolPreset

/** Maps a toolbar preset to the session that handles the next pen gesture. */
class ToolSessionFactory {
    fun create(tool: ToolPreset, ctx: ToolContext): ToolSession = when (tool.kind) {
        ToolKind.PEN, ToolKind.HIGHLIGHTER, ToolKind.TAPE -> PenSession(tool, ctx)
        ToolKind.ERASER -> when (tool.eraserMode ?: EraserMode.PARTIAL) {
            EraserMode.PARTIAL -> PartialEraserSession(tool, ctx)
            EraserMode.STROKE -> StrokeEraserSession(tool, ctx)
            EraserMode.LASSO -> LassoEraserSession(tool, ctx)
        }
        ToolKind.LASSO -> ctx.selection?.let { LassoSelectSession(tool, ctx, it) } ?: NoopSession
        ToolKind.SHAPE -> ShapeDragSession(tool, ctx)
        ToolKind.TEXT -> TextPlaceSession(tool, ctx)
        ToolKind.INSERT_SPACE -> InsertSpaceSession(ctx)
        else -> NoopSession
    }
}
