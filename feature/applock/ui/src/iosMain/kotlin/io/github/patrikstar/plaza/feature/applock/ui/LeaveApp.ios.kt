package io.github.patrikstar.plaza.feature.applock.ui

import androidx.compose.runtime.Composable

/** iOS has no Back that leaves an app. */
@Composable
internal actual fun rememberLeaveApp(): () -> Unit = {}
