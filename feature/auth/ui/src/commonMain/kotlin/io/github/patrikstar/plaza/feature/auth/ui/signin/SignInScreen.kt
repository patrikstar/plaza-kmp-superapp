package io.github.patrikstar.plaza.feature.auth.ui.signin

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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.signin.DemoAccountUi
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.signin.PasswordError
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInIntent
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInUiState
import io.github.patrikstar.plaza.feature.auth.presentation.signin.SignInViewModel
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_credentials_rejected
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_demo_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_demo_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_demo_use
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_invalid
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The start screen while signed out (ADR-021). A root screen: system Back leaves the app. */
@Composable
public fun SignInRoute(
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SignInScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun SignInScreen(
    state: SignInUiState,
    onIntent: (SignInIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local text state, like the expense form: the fields own their text, the ViewModel gets every change.
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(SignInIntent.SubmitClicked)
    }

    PlazaScreenScaffold(title = stringResource(Res.string.sign_in_title), modifier = modifier) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            Text(
                text = stringResource(Res.string.sign_in_subtitle),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            PlazaTextField(
                value = email,
                onValueChange = {
                    email = it
                    onIntent(SignInIntent.EmailChanged(it))
                },
                label = stringResource(Res.string.sign_in_email_label),
                modifier = Modifier.semantics { contentType = ContentType.EmailAddress + ContentType.Username },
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
                    onIntent(SignInIntent.PasswordChanged(it))
                },
                label = stringResource(Res.string.sign_in_password_label),
                modifier = Modifier.semantics { contentType = ContentType.Password },
                errorText = state.passwordError?.let { passwordErrorText(it) },
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            if (state.isCredentialsRejected) {
                Text(
                    text = stringResource(Res.string.sign_in_credentials_rejected),
                    style = PlazaTheme.typography.body,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            PlazaButton(
                text = stringResource(Res.string.sign_in_submit),
                onClick = submit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            state.demoAccount?.let { demo ->
                DemoAccountCard(
                    demo = demo,
                    onUse = {
                        email = demo.email
                        password = demo.password
                        onIntent(SignInIntent.EmailChanged(demo.email))
                        onIntent(SignInIntent.PasswordChanged(demo.password))
                    },
                )
            }
        }
    }
}

@Composable
private fun DemoAccountCard(demo: DemoAccountUi, onUse: () -> Unit) {
    PlazaCard(modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.md)) {
        Text(stringResource(Res.string.sign_in_demo_title), style = PlazaTheme.typography.label)
        Text(
            text = stringResource(Res.string.sign_in_demo_body, demo.email, demo.password),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
        PlazaButton(
            text = stringResource(Res.string.sign_in_demo_use),
            onClick = onUse,
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.xs),
        )
    }
}

@Composable
private fun emailErrorText(error: EmailError): String = when (error) {
    EmailError.Required -> stringResource(Res.string.sign_in_email_required)
    EmailError.InvalidFormat -> stringResource(Res.string.sign_in_email_invalid)
}

@Composable
private fun passwordErrorText(error: PasswordError): String = when (error) {
    PasswordError.Required -> stringResource(Res.string.sign_in_password_required)
}

private val previewState = SignInUiState(demoAccount = DemoAccountUi("demo@plaza.dev", "plaza-demo"))

@Preview
@Composable
private fun SignInDarkPreview() {
    PlazaTheme(darkTheme = true) { SignInScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SignInErrorsPreview() {
    PlazaTheme(darkTheme = false) {
        SignInScreen(
            previewState.copy(emailError = EmailError.InvalidFormat, passwordError = PasswordError.Required),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun SignInRejectedPreview() {
    PlazaTheme(darkTheme = true) {
        SignInScreen(previewState.copy(email = "demo@plaza.dev", isCredentialsRejected = true), onIntent = {})
    }
}
