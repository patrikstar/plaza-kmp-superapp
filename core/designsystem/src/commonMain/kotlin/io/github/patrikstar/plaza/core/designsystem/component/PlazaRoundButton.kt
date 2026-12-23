package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import org.jetbrains.compose.resources.painterResource

/** An icon in a filled circle, for a [PlazaAppBar.Centered] bar. */
@Composable
public fun PlazaRoundButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = PlazaTheme.colors.surfaceMuted,
            contentColor = PlazaTheme.colors.textPrimary,
        ),
    ) {
        Icon(icon, contentDescription)
    }
}

@Preview
@Composable
private fun PlazaRoundButtonPreview() {
    PlazaTheme(darkTheme = true) { PlazaRoundButton(painterResource(Res.drawable.ic_arrow_back), "Back", onClick = {}) }
}
