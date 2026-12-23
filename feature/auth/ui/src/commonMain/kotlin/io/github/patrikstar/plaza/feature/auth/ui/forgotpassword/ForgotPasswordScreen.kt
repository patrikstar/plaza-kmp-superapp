package io.github.patrikstar.plaza.feature.auth.ui.forgotpassword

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordIntent
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordUiState
import io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword.ForgotPasswordViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.ui.form.emailErrorText
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.forgot_password_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.forgot_password_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_submit
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun ForgotPasswordRoute(
    route: AuthRoute.ForgotPassword,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ForgotPasswordScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ForgotPasswordScreen(
    state: ForgotPasswordUiState,
    onIntent: (ForgotPasswordIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf(state.email) }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(ForgotPasswordIntent.SubmitClicked)
    }

    PlazaScreenScaffold(
        title = stringResource(Res.string.forgot_password_title),
        modifier = modifier,
        onBack = { onIntent(ForgotPasswordIntent.BackClicked) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            Text(
                text = stringResource(Res.string.forgot_password_subtitle),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            PlazaTextField(
                value = email,
                onValueChange = {
                    email = it
                    onIntent(ForgotPasswordIntent.EmailChanged(it))
                },
                label = stringResource(Res.string.sign_in_email_label),
                modifier = Modifier.semantics { contentType = ContentType.EmailAddress + ContentType.Username },
                errorText = state.emailError?.let { emailErrorText(it) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            PlazaButton(
                text = stringResource(Res.string.sign_in_submit),
                onClick = submit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview
@Composable
private fun ForgotPasswordDarkPreview() {
    PlazaTheme(darkTheme = true) {
        ForgotPasswordScreen(ForgotPasswordUiState(email = "demo@plaza.dev"), onIntent = {})
    }
}

@Preview
@Composable
private fun ForgotPasswordErrorPreview() {
    PlazaTheme(darkTheme = false) {
        ForgotPasswordScreen(ForgotPasswordUiState(emailError = EmailError.Required), onIntent = {})
    }
}
