package io.github.patrikstar.plaza.feature.applock.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.still_here_body_lock
import io.github.patrikstar.plaza.feature.applock.ui.resources.still_here_body_log_out
import io.github.patrikstar.plaza.feature.applock.ui.resources.still_here_log_out
import io.github.patrikstar.plaza.feature.applock.ui.resources.still_here_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.still_here_yes
import org.jetbrains.compose.resources.stringResource

/** Only its buttons close it: a touch outside may be a pocket. */
@Composable
internal fun StillHereDialog(secondsLeft: Int, willLock: Boolean, onStay: () -> Unit, onLogOut: () -> Unit) {
    ConfirmDialog(
        title = stringResource(Res.string.still_here_title),
        body = stringResource(
            if (willLock) Res.string.still_here_body_lock else Res.string.still_here_body_log_out,
            secondsLeft,
        ),
        confirmText = stringResource(Res.string.still_here_yes),
        onConfirm = onStay,
        dismissText = stringResource(Res.string.still_here_log_out),
        onDismiss = onLogOut,
        mustAnswer = true,
    )
}

@Preview
@Composable
private fun StillHereDialogPreview() {
    PlazaTheme(darkTheme = false) { StillHereDialog(secondsLeft = 42, willLock = true, onStay = {}, onLogOut = {}) }
}

@Preview
@Composable
private fun StillHereDialogWithoutPinPreview() {
    PlazaTheme(darkTheme = true) { StillHereDialog(secondsLeft = 7, willLock = false, onStay = {}, onLogOut = {}) }
}
