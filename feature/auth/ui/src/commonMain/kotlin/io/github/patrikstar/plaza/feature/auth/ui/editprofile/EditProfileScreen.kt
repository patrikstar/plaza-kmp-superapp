package io.github.patrikstar.plaza.feature.auth.ui.editprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCountryList
import io.github.patrikstar.plaza.core.designsystem.component.PlazaDateField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoneField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.editprofile.EditProfileIntent
import io.github.patrikstar.plaza.feature.auth.presentation.editprofile.EditProfileUiState
import io.github.patrikstar.plaza.feature.auth.presentation.editprofile.EditProfileViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.PhoneError
import io.github.patrikstar.plaza.feature.auth.ui.label
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.edit_profile_loading
import io.github.patrikstar.plaza.feature.auth.ui.resources.edit_profile_locked
import io.github.patrikstar.plaza.feature.auth.ui.resources.edit_profile_save
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_first_name_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_first_name_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_last_name_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_last_name_required
import io.github.patrikstar.plaza.feature.auth.ui.signup.NameField
import io.github.patrikstar.plaza.feature.auth.ui.signup.birthDateErrorText
import io.github.patrikstar.plaza.feature.auth.ui.signup.nameErrorText
import io.github.patrikstar.plaza.feature.auth.ui.signup.phoneErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018): no scaffold. */
@Composable
public fun EditProfileRoute(
    route: AuthRoute.EditProfile,
    modifier: Modifier = Modifier,
    viewModel: EditProfileViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    EditProfileScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun EditProfileScreen(
    state: EditProfileUiState,
    onIntent: (EditProfileIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = state.part.label(),
            onCancel = { onIntent(EditProfileIntent.CloseClicked) },
            confirmText = stringResource(Res.string.edit_profile_save),
            onConfirm = { onIntent(EditProfileIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        when {
            state.isLoading -> LoadingPlaceholder(
                stringResource(Res.string.edit_profile_loading),
                PaddingValues(PlazaSpacing.md),
            ) { SkeletonCard(SkeletonRowLines) }
            state.isLocked -> Text(
                text = stringResource(Res.string.edit_profile_locked),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
                modifier = Modifier
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(bottom = PlazaSpacing.lg)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            state.part == ProfilePart.Country -> PlazaCountryList(
                selectedCode = state.countryCode,
                onSelect = { onIntent(EditProfileIntent.CountrySelected(it)) },
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
            ) { Fields(state, onIntent) }
        }
    }
}

@Composable
private fun Fields(state: EditProfileUiState, onIntent: (EditProfileIntent) -> Unit) {
    when (state.part) {
        ProfilePart.Name -> NameFields(state, onIntent)
        ProfilePart.BirthDate -> PlazaDateField(
            epochDay = state.birthDate?.epochDay,
            text = state.birthDate?.let { PlazaStrings.longDate(it.day, it.month, it.year) }.orEmpty(),
            label = state.part.label(),
            onSelect = { onIntent(EditProfileIntent.BirthDateSelected(it)) },
            errorText = state.birthDateError?.let { birthDateErrorText(it, state.minAge) },
        )
        ProfilePart.Phone -> PhoneField(state, onIntent)
        // A list with its own scrolling.
        ProfilePart.Country -> Unit
    }
}

// The texts are local, as in the other forms: a field whose value lags behind the keyboard drops characters.

@Composable
private fun NameFields(state: EditProfileUiState, onIntent: (EditProfileIntent) -> Unit) {
    var firstName by rememberSaveable { mutableStateOf(state.firstName) }
    var lastName by rememberSaveable { mutableStateOf(state.lastName) }
    firstName?.let { value ->
        NameField(
            value = value,
            onValueChange = {
                firstName = it
                onIntent(EditProfileIntent.FirstNameChanged(it))
            },
            label = stringResource(Res.string.sign_up_first_name_label),
            autofill = ContentType.PersonFirstName,
            errorText = state.firstNameError?.let {
                nameErrorText(it, Res.string.sign_up_first_name_required, state.maxNameLength)
            },
        )
    }
    lastName?.let { value ->
        NameField(
            value = value,
            onValueChange = {
                lastName = it
                onIntent(EditProfileIntent.LastNameChanged(it))
            },
            label = stringResource(Res.string.sign_up_last_name_label),
            autofill = ContentType.PersonLastName,
            errorText = state.lastNameError?.let {
                nameErrorText(it, Res.string.sign_up_last_name_required, state.maxNameLength)
            },
        )
    }
}

@Composable
private fun PhoneField(state: EditProfileUiState, onIntent: (EditProfileIntent) -> Unit) {
    var phone by rememberSaveable { mutableStateOf(state.phone) }
    PlazaPhoneField(
        value = phone,
        onValueChange = {
            phone = it
            onIntent(EditProfileIntent.PhoneChanged(it))
        },
        label = state.part.label(),
        errorText = state.phoneError?.let { phoneErrorText(it) },
        imeAction = ImeAction.Done,
        keyboardActions = KeyboardActions(onDone = { onIntent(EditProfileIntent.SaveClicked) }),
    )
}

@Preview
@Composable
private fun EditPhonePreview() {
    PlazaTheme(darkTheme = true) {
        EditProfileScreen(
            EditProfileUiState(
                part = ProfilePart.Phone,
                isLoading = false,
                phone = "+38050123",
                phoneError = PhoneError.InvalidFormat,
            ),
            onIntent = {},
        )
    }
}
