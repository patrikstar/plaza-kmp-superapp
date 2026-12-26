package io.github.patrikstar.plaza.feature.subscriptions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.firstGrapheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import org.jetbrains.compose.resources.painterResource

/**
 * A subscription at the start of a row: the service's icon on the brand's color, its first letter where there is no icon,
 * and [TintTile] for one added by hand. Decorative: the row's title is what screen readers read.
 */
@Composable
internal fun ServiceMark(name: String, mark: ServiceMarkUi?, modifier: Modifier = Modifier) {
    if (mark == null) {
        TintTile(name, modifier)
        return
    }
    val background = Color(OPAQUE or mark.color)
    val content = if (background.luminance() > LIGHT) Color.Black else Color.White
    val shape = RoundedCornerShape(PlazaRadius.md)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(44.dp)
            .background(background, shape)
            // A black brand would have no edge on a dark screen.
            .border(1.dp, PlazaTheme.colors.borderSubtle, shape)
            .clearAndSetSemantics { },
    ) {
        val icon = serviceIcons[mark.serviceId]
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp), tint = content)
        } else {
            Text(name.firstGrapheme().uppercase(), style = PlazaTheme.typography.rowTitle, color = content)
        }
    }
}

private const val OPAQUE = 0xFF shl 24

/** Yellow and light green need dark content; red and orange read better with white. */
private const val LIGHT = 0.4f

@Preview
@Composable
private fun ServiceMarkPreview() {
    PlazaTheme(darkTheme = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
            ServiceMark("Spotify", ServiceMarkUi("spotify", 0x1ED760))
            ServiceMark("Notion", ServiceMarkUi("notion", 0x000000))
            ServiceMark("Disney+", ServiceMarkUi("disney-plus", 0x113CCF))
            ServiceMark("Gym", mark = null)
        }
    }
}
