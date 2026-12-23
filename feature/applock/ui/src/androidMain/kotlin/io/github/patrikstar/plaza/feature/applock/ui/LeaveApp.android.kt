package io.github.patrikstar.plaza.feature.applock.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberLeaveApp(): () -> Unit {
    val activity = LocalActivity.current
    return { activity?.moveTaskToBack(true) }
}
