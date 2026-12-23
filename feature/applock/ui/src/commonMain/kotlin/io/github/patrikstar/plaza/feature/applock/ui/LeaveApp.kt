package io.github.patrikstar.plaza.feature.applock.ui

import androidx.compose.runtime.Composable

/** What Back does on the lock: the app goes to the background and stays locked. */
@Composable
internal expect fun rememberLeaveApp(): () -> Unit
