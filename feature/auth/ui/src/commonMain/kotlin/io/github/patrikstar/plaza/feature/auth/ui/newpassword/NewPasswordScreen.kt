package io.github.patrikstar.plaza.feature.auth.ui.newpassword

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordIntent
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordUiState
import io.github.patrikstar.plaza.feature.auth.presentation.newpassword.NewPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.ui.form.newPasswordErrorText
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_expired
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_restart
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.new_password_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun NewPasswordRoute(
    route: AuthRoute.NewPassword,
    modifier: Modifier = Modifier,
    viewModel: NewPasswordViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    NewPasswordScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    SavePasswordEffect(state.canSavePassword)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun NewPasswordScreen(
    state: NewPasswordUiState,
    onIntent: (NewPasswordIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.new_password_title),
        modifier = modifier,
        onBack = { onIntent(NewPasswordIntent.BackClicked) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            if (state.isExpired) {
                ExpiredReset(onRestart = { onIntent(NewPasswordIntent.BackClicked) })
            } else {
                NewPasswordForm(state, onIntent)
            }
        }
    }
}

@Composable
private fun NewPasswordForm(state: NewPasswordUiState, onIntent: (NewPasswordIntent) -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(NewPasswordIntent.SubmitClicked)
    }
    Text(
        text = stringResource(Res.string.new_password_subtitle),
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
        value = password,
        onValueChange = {
            password = it
            onIntent(NewPasswordIntent.PasswordChanged(it))
        },
        label = stringResource(Res.string.new_password_label),
        modifier = Modifier.semantics { contentType = ContentType.NewPassword },
        errorText = state.passwordError?.let {
            newPasswordErrorText(it, state.minPasswordLength, state.maxPasswordLength)
        },
        keyboardActions = KeyboardActions(onDone = { submit() }),
    )
    PlazaButton(
        text = stringResource(Res.string.new_password_submit),
        onClick = submit,
        enabled = state.canSubmit,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ExpiredReset(onRestart: () -> Unit) {
    Text(
        text = stringResource(Res.string.new_password_expired),
        style = PlazaTheme.typography.body,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    PlazaButton(
        text = stringResource(Res.string.new_password_restart),
        onClick = onRestart,
        modifier = Modifier.fillMaxWidth(),
    )
}

private val previewState = NewPasswordUiState(email = "demo@plaza.dev")

@Preview
@Composable
private fun NewPasswordDarkPreview() {
    PlazaTheme(darkTheme = true) { NewPasswordScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun NewPasswordErrorPreview() {
    PlazaTheme(darkTheme = false) {
        NewPasswordScreen(previewState.copy(passwordError = NewPasswordError.TooShort), onIntent = {})
    }
}

@Preview
@Composable
private fun NewPasswordExpiredPreview() {
    PlazaTheme(darkTheme = true) { NewPasswordScreen(previewState.copy(isExpired = true), onIntent = {}) }
}
