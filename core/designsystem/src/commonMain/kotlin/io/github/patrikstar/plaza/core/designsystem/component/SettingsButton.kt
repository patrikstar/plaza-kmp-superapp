package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_settings
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_settings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The gear that leads to Settings from the intro of the signed-out app; the main screen has [PlazaAppBar.Personal]. */
@Composable
public fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(Res.drawable.ic_settings),
            contentDescription = stringResource(Res.string.plaza_settings),
        )
    }
}

@Preview
@Composable
private fun SettingsButtonPreview() {
    PlazaTheme(darkTheme = true) { SettingsButton(onClick = {}) }
}
