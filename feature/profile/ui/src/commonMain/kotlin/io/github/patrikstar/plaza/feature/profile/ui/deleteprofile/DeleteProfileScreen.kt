package io.github.patrikstar.plaza.feature.profile.ui.deleteprofile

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
import io.github.patrikstar.plaza.core.designsystem.effect.SavePasswordEffect
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeletePasswordError
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileDialog
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileIntent
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileUiState
import io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile.DeleteProfileViewModel
import io.github.patrikstar.plaza.feature.profile.ui.resources.Res
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_body
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_loan_body
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_loan_title
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_money_held_body
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_money_held_title
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_password_label
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_password_required
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_password_wrong
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_submit
import io.github.patrikstar.plaza.feature.profile.ui.resources.delete_profile_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun DeleteProfileRoute(
    modifier: Modifier = Modifier,
    viewModel: DeleteProfileViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    DeleteProfileScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    // Nobody needs the password of a deleted profile.
    SavePasswordEffect(canSave = false)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog as? DeleteProfileDialog) {
                DeleteProfileDialog.MoneyHeld -> MessageDialog(
                    title = stringResource(Res.string.delete_profile_money_held_title),
                    body = stringResource(Res.string.delete_profile_money_held_body),
                    onDismiss = onDismiss,
                )
                DeleteProfileDialog.LoanOpen -> MessageDialog(
                    title = stringResource(Res.string.delete_profile_loan_title),
                    body = stringResource(Res.string.delete_profile_loan_body),
                    onDismiss = onDismiss,
                )
                null -> Unit
            }
        },
    )
}

@Composable
internal fun DeleteProfileScreen(
    state: DeleteProfileUiState,
    onIntent: (DeleteProfileIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(DeleteProfileIntent.SubmitClicked)
    }

    PlazaScreenScaffold(
        title = stringResource(Res.string.delete_profile_title),
        modifier = modifier,
        onBack = { onIntent(DeleteProfileIntent.BackClicked) },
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
                text = stringResource(Res.string.delete_profile_body),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
            PlazaPasswordField(
                value = password,
                onValueChange = {
                    password = it
                    onIntent(DeleteProfileIntent.PasswordChanged(it))
                },
                label = stringResource(Res.string.delete_profile_password_label),
                modifier = Modifier.semantics { contentType = ContentType.Password },
                errorText = state.passwordError?.let { passwordErrorText(it) },
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )
            PlazaButton(
                text = stringResource(Res.string.delete_profile_submit),
                onClick = submit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun passwordErrorText(error: DeletePasswordError): String = when (error) {
    DeletePasswordError.Required -> stringResource(Res.string.delete_profile_password_required)
    DeletePasswordError.Wrong -> stringResource(Res.string.delete_profile_password_wrong)
}

@Preview
@Composable
private fun DeleteProfileDarkPreview() {
    PlazaTheme(darkTheme = true) { DeleteProfileScreen(DeleteProfileUiState(), onIntent = {}) }
}

@Preview
@Composable
private fun DeleteProfileWrongPasswordPreview() {
    PlazaTheme(darkTheme = false) {
        DeleteProfileScreen(DeleteProfileUiState(passwordError = DeletePasswordError.Wrong), onIntent = {})
    }
}
