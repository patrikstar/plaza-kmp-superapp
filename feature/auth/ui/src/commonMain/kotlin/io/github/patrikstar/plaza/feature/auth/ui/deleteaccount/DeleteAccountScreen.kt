package io.github.patrikstar.plaza.feature.auth.ui.deleteaccount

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
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountIntent
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountUiState
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeleteAccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount.DeletePasswordError
import io.github.patrikstar.plaza.feature.auth.ui.form.SavePasswordEffect
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.delete_account_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.delete_account_password_wrong
import io.github.patrikstar.plaza.feature.auth.ui.resources.delete_account_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.delete_account_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_required
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun DeleteAccountRoute(
    modifier: Modifier = Modifier,
    viewModel: DeleteAccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    DeleteAccountScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    // Nobody needs the password of a deleted account.
    SavePasswordEffect(canSave = false)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun DeleteAccountScreen(
    state: DeleteAccountUiState,
    onIntent: (DeleteAccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(DeleteAccountIntent.SubmitClicked)
    }

    PlazaScreenScaffold(
        title = stringResource(Res.string.delete_account_title),
        modifier = modifier,
        onBack = { onIntent(DeleteAccountIntent.BackClicked) },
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
                text = stringResource(Res.string.delete_account_body),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            PlazaPasswordField(
                value = password,
                onValueChange = {
                    password = it
                    onIntent(DeleteAccountIntent.PasswordChanged(it))
                },
                label = stringResource(Res.string.sign_in_password_label),
                modifier = Modifier.semantics { contentType = ContentType.Password },
                errorText = state.passwordError?.let { passwordErrorText(it) },
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
            PlazaButton(
                text = stringResource(Res.string.delete_account_submit),
                onClick = submit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun passwordErrorText(error: DeletePasswordError): String = when (error) {
    DeletePasswordError.Required -> stringResource(Res.string.sign_in_password_required)
    DeletePasswordError.Wrong -> stringResource(Res.string.delete_account_password_wrong)
}

@Preview
@Composable
private fun DeleteAccountDarkPreview() {
    PlazaTheme(darkTheme = true) { DeleteAccountScreen(DeleteAccountUiState(), onIntent = {}) }
}

@Preview
@Composable
private fun DeleteAccountWrongPasswordPreview() {
    PlazaTheme(darkTheme = false) {
        DeleteAccountScreen(DeleteAccountUiState(passwordError = DeletePasswordError.Wrong), onIntent = {})
    }
}
