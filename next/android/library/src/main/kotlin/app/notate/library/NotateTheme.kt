package app.notate.library

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.notate.core.doc.settings.Skin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope

/**
 * The chosen skin for Compose screens. Reading any of these in composition (or in a draw block) subscribes to the skin, so
 * screens repaint as soon as the setting changes. Set by the app at startup. Main thread.
 */
object Skins {
    var skin: Skin by mutableStateOf(Skin.PAPER)
    val surface: Color get() = Color(skin.surface)
    val ink: Color get() = Color(skin.ink)
    val secondary: Color get() = Color(skin.secondary)
    val rule: Color get() = Color(skin.rule)
    val accent: Color get() = Color(skin.accent)
}

/** Colour scheme of [skin]: light, flat, no tonal surfaces (04 §10). */
fun notateColorScheme(skin: Skin) = lightColorScheme(
    primary = Color(skin.accent),
    onPrimary = Color.White,
    secondary = Color(skin.accent),
    onSecondary = Color.White,
    background = Color(skin.surface),
    onBackground = Color(skin.ink),
    surface = Color(skin.surface),
    onSurface = Color(skin.ink),
    surfaceVariant = Color(skin.surface),
    onSurfaceVariant = Color(skin.secondary),
    outline = Color(skin.rule),
)

/** Indication that draws nothing: no ripple or fade, which would cost e-ink refreshes. */
private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = NoIndicationNode()

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = -1
}

private class NoIndicationNode : DelegatingNode(), DrawModifierNode {
    override fun ContentDrawScope.draw() = drawContent()
}

/** App-wide Compose theme: the chosen skin, no ripple. Call from composition on the main thread. */
@Composable
fun NotateTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = notateColorScheme(Skins.skin)) {
        CompositionLocalProvider(LocalIndication provides NoIndication, content = content)
    }
}
