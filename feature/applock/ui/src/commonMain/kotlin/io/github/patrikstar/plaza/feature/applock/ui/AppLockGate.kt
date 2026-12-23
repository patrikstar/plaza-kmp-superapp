package io.github.patrikstar.plaza.feature.applock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.window.LocalScreensGuard
import io.github.patrikstar.plaza.core.designsystem.window.ScreensGuard
import io.github.patrikstar.plaza.core.designsystem.window.reportsUserActions
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockDialog
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockIntent
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockStage
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockViewModel
import io.github.patrikstar.plaza.feature.applock.ui.lock.LockScreen
import io.github.patrikstar.plaza.feature.applock.ui.lock.StillHereDialog
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_forgot_body
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_forgot_confirm
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_forgot_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Stands around all screens (ADR-042): counts what the user does, asks "Are you still here?" and covers the screens while the
 * app is locked. They stay composed under the lock, not drawn and without their sheets and dialogs ([ScreensGuard]):
 * leaving the composition would clear their ViewModels, and with them what the user was typing.
 */
@Composable
public fun AppLockGate(screens: @Composable () -> Unit) {
    val viewModel = koinViewModel<LockViewModel>()
    // Collected in the background too: coming back, the first frame must already be locked.
    val state by viewModel.state.collectAsState()
    val overlays by viewModel.overlays.collectAsState()

    LifecycleStartEffect(viewModel) {
        viewModel.onIntent(LockIntent.AppShown)
        onStopOrDispose { viewModel.onIntent(LockIntent.AppHidden) }
    }

    val isHidden = state.stage == LockStage.Locked || state.stage == LockStage.Closing
    val guard = remember(isHidden, viewModel) {
        ScreensGuard(isHidden, onUserAction = { viewModel.onIntent(LockIntent.UserActed) })
    }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isHidden) {
        // Also closes the keyboard.
        if (isHidden) focusManager.clearFocus(force = true)
    }

    Box(Modifier.fillMaxSize().reportsUserActions(guard.onUserAction)) {
        CompositionLocalProvider(LocalScreensGuard provides guard) {
            Box(if (isHidden) Modifier.unseen() else Modifier) { screens() }
        }
        when (state.stage) {
            LockStage.Open -> Unit
            LockStage.Asking -> StillHereDialog(
                secondsLeft = state.secondsLeft,
                willLock = state.hasPin,
                onStay = { viewModel.onIntent(LockIntent.StayClicked) },
                onLogOut = { viewModel.onIntent(LockIntent.LogOutClicked) },
            )
            LockStage.Locked -> LockScreen(state, viewModel::onIntent)
            LockStage.Closing -> Box(Modifier.fillMaxSize().background(PlazaTheme.colors.bgCanvas))
        }
    }
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                LockDialog.ConfirmForgotPin -> ConfirmDialog(
                    title = stringResource(Res.string.lock_forgot_title),
                    body = stringResource(Res.string.lock_forgot_body),
                    confirmText = stringResource(Res.string.lock_forgot_confirm),
                    onConfirm = { viewModel.onIntent(LockIntent.ForgotPinConfirmed) },
                    onDismiss = onDismiss,
                )
            }
        },
    )
}

/** Neither drawn nor read out. */
private fun Modifier.unseen(): Modifier = drawWithContent {}.clearAndSetSemantics {}
