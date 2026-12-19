package io.github.patrikstar.plaza.feature.auth.ui.verifycode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCodeField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.CodeError
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeIntent
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeUiState
import io.github.patrikstar.plaza.feature.auth.presentation.verifycode.VerifyCodeViewModel
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_back_to_sign_in
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_demo
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_error_expired
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_error_invalid
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_error_too_many_attempts
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_field
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_loading
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_resend
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_resend_in
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_sent_to
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.verify_code_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun VerifyCodeRoute(
    challengeId: String,
    modifier: Modifier = Modifier,
    viewModel: VerifyCodeViewModel = koinViewModel { parametersOf(challengeId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    VerifyCodeScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun VerifyCodeScreen(
    state: VerifyCodeUiState,
    onIntent: (VerifyCodeIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.verify_code_title),
        modifier = modifier,
        onBack = { onIntent(VerifyCodeIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.verify_code_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines)
            }
        } else {
            CodeForm(state, onIntent, Modifier.padding(contentPadding))
        }
    }
}

@Composable
private fun CodeForm(state: VerifyCodeUiState, onIntent: (VerifyCodeIntent) -> Unit, modifier: Modifier) {
    val codeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { codeFocus.requestFocus() }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).then(modifier),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
    ) {
        Text(
            text = stringResource(Res.string.verify_code_sent_to, state.codeLength, state.email),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
        PlazaCodeField(
            value = state.code,
            length = state.codeLength,
            onValueChange = { onIntent(VerifyCodeIntent.CodeChanged(it)) },
            accessibilityLabel = stringResource(Res.string.verify_code_field),
            modifier = Modifier
                .focusRequester(codeFocus)
                .semantics { contentType = ContentType.SmsOtpCode },
            errorText = state.codeError?.let { codeErrorText(it) },
            enabled = !state.isLocked,
        )
        if (state.isLocked) {
            PlazaButton(
                text = stringResource(Res.string.verify_code_back_to_sign_in),
                onClick = { onIntent(VerifyCodeIntent.BackClicked) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            PlazaButton(
                text = stringResource(Res.string.verify_code_submit),
                onClick = { onIntent(VerifyCodeIntent.SubmitClicked) },
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            PlazaButton(
                text = resendText(state.resendSecondsLeft),
                onClick = { onIntent(VerifyCodeIntent.ResendClicked) },
                enabled = state.canResend,
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        state.demoCode?.let { code ->
            PlazaCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(Res.string.verify_code_demo, code),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun resendText(secondsLeft: Int): String = if (secondsLeft > 0) {
    stringResource(
        Res.string.verify_code_resend_in,
        "${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}",
    )
} else {
    stringResource(Res.string.verify_code_resend)
}

@Composable
private fun codeErrorText(error: CodeError): String = when (error) {
    CodeError.Invalid -> stringResource(Res.string.verify_code_error_invalid)
    CodeError.Expired -> stringResource(Res.string.verify_code_error_expired)
    CodeError.TooManyAttempts -> stringResource(Res.string.verify_code_error_too_many_attempts)
}

private val previewState = VerifyCodeUiState(
    isLoading = false,
    email = "demo@plaza.dev",
    codeLength = 6,
    code = "123",
    resendSecondsLeft = 27,
    demoCode = "123456",
)

@Composable
private fun PreviewScreen(state: VerifyCodeUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) { VerifyCodeScreen(state = state, onIntent = {}) }
}

@Preview
@Composable
private fun VerifyCodeDarkPreview() {
    PreviewScreen(previewState, dark = true)
}

@Preview
@Composable
private fun VerifyCodeWrongCodePreview() {
    PreviewScreen(
        previewState.copy(code = "000000", codeError = CodeError.Invalid, canResend = true, resendSecondsLeft = 0),
        dark = false,
    )
}

@Preview
@Composable
private fun VerifyCodeLockedPreview() {
    PreviewScreen(previewState.copy(code = "000000", codeError = CodeError.TooManyAttempts), dark = true)
}

@Preview
@Composable
private fun VerifyCodeLoadingPreview() {
    PreviewScreen(VerifyCodeUiState(isLoading = true), dark = true)
}
