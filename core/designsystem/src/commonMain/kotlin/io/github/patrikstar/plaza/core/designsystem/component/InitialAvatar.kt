package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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

/** The first letter of [name] in a circle. Decorative: the name shown next to it is what screen readers read. */
@Composable
public fun InitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(PlazaTheme.colors.surfaceRaised)
            .clearAndSetSemantics { },
    ) {
        Text(name.take(1).uppercase(), style = PlazaTheme.typography.label)
    }
}

@Preview
@Composable
private fun InitialAvatarPreview() {
    PlazaTheme(darkTheme = true) {
        InitialAvatar("Olena")
    }
}
