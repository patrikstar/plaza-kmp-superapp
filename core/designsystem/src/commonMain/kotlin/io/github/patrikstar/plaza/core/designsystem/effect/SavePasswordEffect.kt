package io.github.patrikstar.plaza.core.designsystem.effect

import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Compose offers what was typed to the phone's password manager once the fields are gone, no matter why. This keeps a rejected or
 * abandoned password from being saved over a good one: leaving the screen without [canSave] drops it.
 *
 * Acts when the screen starts to leave: by `onDispose` Compose has already handed the password over. Not on a pause: the
 * manager's own window, e.g. asking for a fingerprint, pauses the app too.
 */
@Composable
public fun SavePasswordEffect(canSave: Boolean) {
    val autofill = LocalAutofillManager.current
    val isLeaving = LocalNavAnimatedContentScope.current.transition.targetState == EnterExitState.PostExit
    LaunchedEffect(isLeaving) {
        if (isLeaving && !canSave) autofill?.cancel()
    }
}
