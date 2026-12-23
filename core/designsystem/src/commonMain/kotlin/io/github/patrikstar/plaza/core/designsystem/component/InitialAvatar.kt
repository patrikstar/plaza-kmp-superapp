package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * The first character of [name] (a whole grapheme, see [firstGrapheme]) in a circle. Decorative: the name shown
 * next to it is what screen readers read.
 * The fill is `surface.muted`, which stands out on the canvas, cards and sheets in both themes.
 */
@Composable
public fun InitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val tint = PlazaTint.of(name)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.container)
            .clearAndSetSemantics { },
    ) {
        Text(
            name.firstGrapheme().uppercase(),
            style = PlazaTheme.typography.label,
            color = tint.content,
        )
    }
}

@Preview
@Composable
private fun InitialAvatarDarkPreview() {
    PlazaTheme(darkTheme = true) {
        Box(Modifier.background(PlazaTheme.colors.surfaceDefault).padding(PlazaSpacing.md)) { InitialAvatar("Olena") }
    }
}

@Preview
@Composable
private fun InitialAvatarLightPreview() {
    PlazaTheme(darkTheme = false) {
        Box(Modifier.background(PlazaTheme.colors.surfaceDefault).padding(PlazaSpacing.md)) { InitialAvatar("Olena") }
    }
}
