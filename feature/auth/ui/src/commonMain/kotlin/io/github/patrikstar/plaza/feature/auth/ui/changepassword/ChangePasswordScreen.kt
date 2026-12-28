package io.github.patrikstar.plaza.feature.auth.ui.changepassword

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.effect.SavePasswordEffect
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.ChangePasswordIntent
import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.ChangePasswordUiState
import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.ChangePasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.changepassword.CurrentPasswordError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.ui.form.newPasswordErrorText
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_current_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_current_wrong
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_done
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_done_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.change_password_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_required
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun ChangePasswordRoute(
    modifier: Modifier = Modifier,
    viewModel: ChangePasswordViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ChangePasswordScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    SavePasswordEffect(state.isChanged)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ChangePasswordScreen(
    state: ChangePasswordUiState,
    onIntent: (ChangePasswordIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.change_password_title),
        modifier = modifier,
        onBack = { onIntent(ChangePasswordIntent.BackClicked) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            if (state.isChanged) {
                Changed(onDone = { onIntent(ChangePasswordIntent.BackClicked) })
            } else {
                ChangePasswordForm(state, onIntent)
            }
        }
    }
}

@Composable
private fun ChangePasswordForm(state: ChangePasswordUiState, onIntent: (ChangePasswordIntent) -> Unit) {
    var current by rememberSaveable { mutableStateOf("") }
    var new by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(ChangePasswordIntent.SubmitClicked)
    }
    Text(
        text = stringResource(Res.string.change_password_subtitle),
        style = PlazaTheme.typography.body,
        color = PlazaTheme.colors.textSecondary,
    )
    PlazaTextField(
        value = state.email,
        onValueChange = {},
        label = stringResource(Res.string.sign_in_email_label),
        modifier = Modifier.semantics { contentType = ContentType.EmailAddress + ContentType.Username },
        readOnly = true,
    )
    PlazaPasswordField(
        value = current,
        onValueChange = {
            current = it
            onIntent(ChangePasswordIntent.CurrentChanged(it))
        },
        label = stringResource(Res.string.change_password_current_label),
        modifier = Modifier.semantics { contentType = ContentType.Password },
        errorText = state.currentError?.text(),
        imeAction = ImeAction.Next,
    )
    PlazaPasswordField(
        value = new,
        onValueChange = {
            new = it
            onIntent(ChangePasswordIntent.NewChanged(it))
        },
        label = stringResource(Res.string.new_password_label),
        modifier = Modifier.semantics { contentType = ContentType.NewPassword },
        errorText = state.newError?.let { newPasswordErrorText(it, state.minPasswordLength, state.maxPasswordLength) },
        keyboardActions = KeyboardActions(onDone = { submit() }),
    )
    PlazaButton(
        text = stringResource(Res.string.change_password_submit),
        onClick = submit,
        enabled = state.canSubmit,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CurrentPasswordError.text(): String = when (this) {
    CurrentPasswordError.Required -> stringResource(Res.string.sign_in_password_required)
    CurrentPasswordError.Wrong -> stringResource(Res.string.change_password_current_wrong)
}

@Composable
private fun Changed(onDone: () -> Unit) {
    Text(
        text = stringResource(Res.string.change_password_done_body),
        style = PlazaTheme.typography.body,
        color = PlazaTheme.colors.textPrimary,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    PlazaButton(
        text = stringResource(Res.string.change_password_done),
        onClick = onDone,
        modifier = Modifier.fillMaxWidth(),
    )
}

private val previewState = ChangePasswordUiState(email = "demo@plaza.dev")

@Preview
@Composable
private fun ChangePasswordDarkPreview() {
    PlazaTheme(darkTheme = true) { ChangePasswordScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ChangePasswordErrorsPreview() {
    PlazaTheme(darkTheme = false) {
        ChangePasswordScreen(
            previewState.copy(currentError = CurrentPasswordError.Wrong, newError = NewPasswordError.TooShort),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun ChangePasswordDonePreview() {
    PlazaTheme(darkTheme = true) { ChangePasswordScreen(previewState.copy(isChanged = true), onIntent = {}) }
}
