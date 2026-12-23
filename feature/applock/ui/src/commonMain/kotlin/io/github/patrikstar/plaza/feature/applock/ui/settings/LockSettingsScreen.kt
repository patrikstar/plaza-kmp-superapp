package io.github.patrikstar.plaza.feature.applock.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsIntent
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsUiState
import io.github.patrikstar.plaza.feature.applock.presentation.settings.LockSettingsViewModel
import io.github.patrikstar.plaza.feature.applock.ui.biometrics.rememberBiometrics
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_title
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_use_pin
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_biometrics
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_change
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_lock
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_off
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_on
import io.github.patrikstar.plaza.feature.applock.ui.resources.lock_settings_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun LockSettingsRoute(modifier: Modifier = Modifier, viewModel: LockSettingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val toggle = { viewModel.onIntent(LockSettingsIntent.BiometricsToggled) }
    // Turning biometrics on takes the person they belong to.
    val biometrics = rememberBiometrics(
        title = stringResource(Res.string.biometrics_title),
        usePin = stringResource(Res.string.biometrics_use_pin),
        onAccepted = toggle,
    )

    LockSettingsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBiometricsClick = (if (state.isBiometricsOn) toggle else biometrics::ask).takeIf { biometrics.isAvailable },
        modifier = modifier,
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

/** @param onBiometricsClick `null` where the device has none set up. */
@Composable
internal fun LockSettingsScreen(
    state: LockSettingsUiState,
    onIntent: (LockSettingsIntent) -> Unit,
    onBiometricsClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.lock_settings_title),
        modifier = modifier,
        onBack = { onIntent(LockSettingsIntent.BackClicked) },
    ) { contentPadding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
            SwitchRow(
                text = stringResource(Res.string.lock_settings_lock),
                isOn = state.isLockOn,
                onClick = { onIntent(LockSettingsIntent.LockToggled) },
            )
            Text(
                stringResource(if (state.isLockOn) Res.string.lock_settings_on else Res.string.lock_settings_off),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
                modifier = Modifier.padding(bottom = PlazaSpacing.sm),
            )
            if (state.isLockOn) {
                if (onBiometricsClick != null) {
                    SwitchRow(
                        text = stringResource(Res.string.lock_settings_biometrics),
                        isOn = state.isBiometricsOn,
                        onClick = onBiometricsClick,
                    )
                }
                PlazaButton(
                    text = stringResource(Res.string.lock_settings_change),
                    onClick = { onIntent(LockSettingsIntent.ChangePinClicked) },
                    style = PlazaButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.md),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(text: String, isOn: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = isOn, role = Role.Switch, onValueChange = { onClick() }),
    ) {
        Text(
            text,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.weight(1f).padding(end = PlazaSpacing.md),
        )
        // The row handles the click and announces the state; the switch only draws it.
        Switch(
            checked = isOn,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = PlazaTheme.colors.brandPrimary),
        )
    }
}

@Composable
private fun PreviewScreen(state: LockSettingsUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) { LockSettingsScreen(state, onIntent = {}, onBiometricsClick = {}) }
}

@Preview
@Composable
private fun LockSettingsOnPreview() {
    PreviewScreen(LockSettingsUiState(isLockOn = true, isBiometricsOn = true), dark = true)
}

@Preview
@Composable
private fun LockSettingsOffPreview() {
    PreviewScreen(LockSettingsUiState(), dark = false)
}
