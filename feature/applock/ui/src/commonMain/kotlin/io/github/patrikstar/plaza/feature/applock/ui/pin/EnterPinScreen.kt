package io.github.patrikstar.plaza.feature.applock.ui.pin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal
import io.github.patrikstar.plaza.feature.applock.presentation.pin.EnterPinIntent
import io.github.patrikstar.plaza.feature.applock.presentation.pin.EnterPinUiState
import io.github.patrikstar.plaza.feature.applock.presentation.pin.EnterPinViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.pin.PinStep
import io.github.patrikstar.plaza.feature.applock.ui.Explanation
import io.github.patrikstar.plaza.feature.applock.ui.biometrics.rememberBiometrics
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_offer_body
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_offer_later
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_offer_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_offer_yes
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_use_pin
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_current
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_new
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_repeat
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun EnterPinRoute(
    goal: PinGoal,
    modifier: Modifier = Modifier,
    viewModel: EnterPinViewModel = koinViewModel { parametersOf(goal) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    // Asked once here too, so nobody turns on a fingerprint that doesn't open anything.
    val biometrics = rememberBiometrics(
        title = stringResource(Res.string.biometrics_title),
        usePin = stringResource(Res.string.biometrics_use_pin),
        onAccepted = { viewModel.onIntent(EnterPinIntent.BiometricsAccepted) },
    )
    LaunchedEffect(biometrics.isAvailable) {
        viewModel.onIntent(EnterPinIntent.BiometricsChecked(biometrics.isAvailable))
    }

    EnterPinScreen(state, viewModel::onIntent, onTurnOnBiometrics = biometrics::ask, modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun EnterPinScreen(
    state: EnterPinUiState,
    onIntent: (EnterPinIntent) -> Unit,
    onTurnOnBiometrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.pin_title),
        modifier = modifier,
        onBack = { onIntent(EnterPinIntent.BackClicked) },
    ) { contentPadding ->
        val content = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)
        if (state.step == PinStep.OfferBiometrics) {
            BiometricsOffer(onIntent, onTurnOnBiometrics, content)
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = content,
            ) {
                PinPad(
                    title = state.step.title(),
                    pin = state.pin,
                    onDigit = { onIntent(EnterPinIntent.DigitClicked(it)) },
                    onBackspace = { onIntent(EnterPinIntent.BackspaceClicked) },
                    onBiometrics = null,
                )
            }
        }
    }
}

@Composable
private fun BiometricsOffer(onIntent: (EnterPinIntent) -> Unit, onTurnOn: () -> Unit, modifier: Modifier) {
    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = modifier) {
        Explanation(
            title = stringResource(Res.string.biometrics_offer_title),
            paragraphs = listOf(stringResource(Res.string.biometrics_offer_body)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            PlazaButton(
                text = stringResource(Res.string.biometrics_offer_yes),
                onClick = onTurnOn,
                modifier = Modifier.fillMaxWidth(),
            )
            PlazaButton(
                text = stringResource(Res.string.biometrics_offer_later),
                onClick = { onIntent(EnterPinIntent.BiometricsDeclined) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PinStep.title(): String = stringResource(
    when (this) {
        PinStep.Current -> Res.string.pin_current
        PinStep.New -> Res.string.pin_new
        PinStep.Repeat -> Res.string.pin_repeat
        PinStep.OfferBiometrics -> Res.string.biometrics_offer_title
    },
)

@Composable
private fun PreviewScreen(state: EnterPinUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) { EnterPinScreen(state, onIntent = {}, onTurnOnBiometrics = {}) }
}

@Preview
@Composable
private fun EnterPinMismatchPreview() {
    PreviewScreen(EnterPinUiState(PinStep.New, PinEntry(error = PinError.Mismatch)), dark = true)
}

@Preview
@Composable
private fun EnterPinRepeatPreview() {
    PreviewScreen(EnterPinUiState(PinStep.Repeat, PinEntry(enteredDigits = 1)), dark = false)
}

@Preview
@Composable
private fun EnterPinBiometricsPreview() {
    PreviewScreen(EnterPinUiState(PinStep.OfferBiometrics), dark = true)
}
