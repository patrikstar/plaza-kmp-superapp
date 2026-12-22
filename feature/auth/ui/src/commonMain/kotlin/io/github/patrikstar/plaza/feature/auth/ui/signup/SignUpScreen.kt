package io.github.patrikstar.plaza.feature.auth.ui.signup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NameError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpIntent
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpUiState
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.ui.form.emailErrorText
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_have_account
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_name_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_name_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_name_too_long
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_password_too_long
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_password_too_short
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun SignUpRoute(
    modifier: Modifier = Modifier,
    viewModel: SignUpViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SignUpScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun SignUpScreen(
    state: SignUpUiState,
    onIntent: (SignUpIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.sign_up_title),
        modifier = modifier,
        onBack = { onIntent(SignUpIntent.BackClicked) },
    ) { contentPadding ->
        SignUpForm(state, onIntent, Modifier.padding(contentPadding))
    }
}

@Composable
private fun SignUpForm(state: SignUpUiState, onIntent: (SignUpIntent) -> Unit, modifier: Modifier) {
    var name by rememberSaveable { mutableStateOf(state.name) }
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(SignUpIntent.SubmitClicked)
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).then(modifier),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
    ) {
        Text(
            text = stringResource(Res.string.sign_up_subtitle),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
        PlazaTextField(
            value = name,
            onValueChange = {
                name = it
                onIntent(SignUpIntent.NameChanged(it))
            },
            label = stringResource(Res.string.sign_up_name_label),
            modifier = Modifier.semantics { contentType = ContentType.PersonFullName },
            errorText = state.nameError?.let { nameErrorText(it, state) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )
        PlazaTextField(
            value = email,
            onValueChange = {
                email = it
                onIntent(SignUpIntent.EmailChanged(it))
            },
            label = stringResource(Res.string.sign_in_email_label),
            modifier = Modifier.semantics { contentType = ContentType.EmailAddress + ContentType.NewUsername },
            errorText = state.emailError?.let { emailErrorText(it) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        )
        PlazaPasswordField(
            value = password,
            onValueChange = {
                password = it
                onIntent(SignUpIntent.PasswordChanged(it))
            },
            label = stringResource(Res.string.sign_in_password_label),
            modifier = Modifier.semantics { contentType = ContentType.NewPassword },
            errorText = state.passwordError?.let { passwordErrorText(it, state) },
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        PlazaButton(
            text = stringResource(Res.string.sign_in_submit),
            onClick = submit,
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth(),
        )
        PlazaButton(
            text = stringResource(Res.string.sign_up_have_account),
            onClick = { onIntent(SignUpIntent.BackClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun nameErrorText(error: NameError, state: SignUpUiState): String = when (error) {
    NameError.Required -> stringResource(Res.string.sign_up_name_required)
    NameError.TooLong -> stringResource(Res.string.sign_up_name_too_long, state.maxNameLength)
}

@Composable
private fun passwordErrorText(error: NewPasswordError, state: SignUpUiState): String = when (error) {
    NewPasswordError.Required -> stringResource(Res.string.sign_in_password_required)
    NewPasswordError.TooShort -> stringResource(Res.string.sign_up_password_too_short, state.minPasswordLength)
    NewPasswordError.TooLong -> stringResource(Res.string.sign_up_password_too_long, state.maxPasswordLength)
}

@Preview
@Composable
private fun SignUpDarkPreview() {
    PlazaTheme(darkTheme = true) { SignUpScreen(SignUpUiState(), onIntent = {}) }
}

@Preview
@Composable
private fun SignUpErrorsPreview() {
    PlazaTheme(darkTheme = false) {
        SignUpScreen(
            SignUpUiState(
                nameError = NameError.Required,
                emailError = EmailError.InvalidFormat,
                passwordError = NewPasswordError.TooShort,
            ),
            onIntent = {},
        )
    }
}
