package io.github.patrikstar.plaza.feature.applock.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.patrikstar.plaza.core.designsystem.component.PlazaMark
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockIntent
import io.github.patrikstar.plaza.feature.applock.presentation.lock.LockUiState
import io.github.patrikstar.plaza.feature.applock.ui.biometrics.rememberBiometrics
import io.github.patrikstar.plaza.feature.applock.ui.pin.PinPad
import io.github.patrikstar.plaza.feature.applock.ui.rememberLeaveApp
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_use_pin
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_enter_pin
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_forgot_pin
import kotlinx.coroutines.awaitCancellation
import org.jetbrains.compose.resources.stringResource

/** Covers the whole app. The system's biometric prompt opens by itself each time the app comes to the front. */
@Composable
internal fun LockScreen(state: LockUiState, onIntent: (LockIntent) -> Unit) {
    val biometrics = rememberBiometrics(
        title = stringResource(Res.string.biometrics_title),
        usePin = stringResource(Res.string.biometrics_use_pin),
        onAccepted = { onIntent(LockIntent.BiometricsAccepted) },
    )
    val canUseBiometrics = state.isBiometricsOn && biometrics.isAvailable
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, canUseBiometrics) {
        if (!canUseBiometrics) return@LaunchedEffect
        // Per start, not per resume: closing the prompt may resume the app, and it would open again for ever.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            lifecycle.withResumed { biometrics.ask() }
            awaitCancellation()
        }
    }
    val leaveApp = rememberLeaveApp()
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = leaveApp,
    )
    LockContent(state.pin, onIntent, onBiometrics = if (canUseBiometrics) biometrics::ask else null)
}

@Composable
private fun LockContent(pin: PinEntry, onIntent: (LockIntent) -> Unit, onBiometrics: (() -> Unit)?) {
    // A Surface also keeps touches from the screens under it.
    Surface(color = PlazaTheme.colors.bgCanvas, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.lg, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(PlazaSpacing.md),
        ) {
            PlazaMark()
            PinPad(
                title = stringResource(Res.string.lock_enter_pin),
                pin = pin,
                onDigit = { onIntent(LockIntent.DigitClicked(it)) },
                onBackspace = { onIntent(LockIntent.BackspaceClicked) },
                onBiometrics = onBiometrics,
            )
            TextButton(onClick = { onIntent(LockIntent.ForgotPinClicked) }) {
                Text(stringResource(Res.string.lock_forgot_pin), style = PlazaTheme.typography.label)
            }
        }
    }
}

@Preview
@Composable
private fun LockScreenPreview() {
    PlazaTheme(darkTheme = true) { LockContent(PinEntry(enteredDigits = 2), onIntent = {}, onBiometrics = {}) }
}

@Preview
@Composable
private fun LockScreenWrongPinPreview() {
    PlazaTheme(darkTheme = false) {
        LockContent(PinEntry(error = PinError.Wrong(attemptsLeft = 3)), onIntent = {}, onBiometrics = null)
    }
}
