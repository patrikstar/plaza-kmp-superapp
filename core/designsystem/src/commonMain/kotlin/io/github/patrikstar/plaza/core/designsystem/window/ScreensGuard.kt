package io.github.patrikstar.plaza.core.designsystem.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * What the lock over the app (ADR-042) needs from everything that opens a window of its own. A sheet or a dialog is drawn above
 * whatever covers the screens, and its touches never reach the screens' window, so each of them asks here.
 *
 * @property isHidden the screens may not be seen now: don't open a window. It opens again afterwards.
 * @property onUserAction somebody is there: a touch, or typing, which comes from the keyboard's own window.
 */
public class ScreensGuard(public val isHidden: Boolean, public val onUserAction: () -> Unit)

public val LocalScreensGuard: ProvidableCompositionLocal<ScreensGuard> =
    compositionLocalOf { ScreensGuard(isHidden = false, onUserAction = {}) }

/** Only watches: the touches still reach the content. */
@Composable
public fun Modifier.reportsUserActions(
    onUserAction: () -> Unit = LocalScreensGuard.current.onUserAction,
): Modifier = pointerInput(onUserAction) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            onUserAction()
        }
    }
}.onPreviewKeyEvent {
    onUserAction()
    false
}

/** The same change callback of a text field, which also counts as an action of the user. */
@Composable
internal fun <T> reportingTyping(onValueChange: (T) -> Unit): (T) -> Unit {
    val guard = LocalScreensGuard.current
    return { value ->
        guard.onUserAction()
        onValueChange(value)
    }
}
