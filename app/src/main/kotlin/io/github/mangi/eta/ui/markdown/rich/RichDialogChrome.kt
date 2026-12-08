package io.github.mangi.eta.ui.markdown.rich

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Dialog-local chrome; deliberately independent of the chat toolbar/input shell. */
internal data class RichDialogPalette(
    val pageBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val disabledForeground: Color,
    val borderSubtle: Color,
    val surfaceElevated: Color,
    val accentBackground: Color,
    val accentForeground: Color,
)

@Composable
internal fun rememberRichDialogPalette(): RichDialogPalette {
    val colors = MiuixTheme.colorScheme
    return RichDialogPalette(
        colors.surface, colors.onSurface, colors.onSurface.copy(alpha = 0.6f),
        colors.onSurface.copy(alpha = 0.3f), colors.onSurface.copy(alpha = 0.12f),
        colors.surface, colors.primary.copy(alpha = 0.12f), colors.primary,
    )
}

@Composable
internal fun RichCircleIconButton(
    onClick: () -> Unit,
    size: Dp,
    contentDescription: String,
    palette: RichDialogPalette,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(size)
            .background(palette.surfaceElevated, CircleShape)
            .semantics { this.contentDescription = contentDescription },
    ) { content() }
}
