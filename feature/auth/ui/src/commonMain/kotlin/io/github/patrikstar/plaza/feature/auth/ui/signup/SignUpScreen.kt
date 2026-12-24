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
import androidx.compose.runtime.LaunchedEffect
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCountryField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaDateField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoneField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.PersonNameError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.PhoneError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpIntent
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpUiState
import io.github.patrikstar.plaza.feature.auth.presentation.signup.SignUpViewModel
import io.github.patrikstar.plaza.feature.auth.ui.form.SavePasswordEffect
import io.github.patrikstar.plaza.feature.auth.ui.form.emailErrorText
import io.github.patrikstar.plaza.feature.auth.ui.form.newPasswordErrorText
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_submit
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_birth_date_future
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_birth_date_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_birth_date_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_birth_date_too_young
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_country_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_country_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_first_name_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_first_name_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_have_account
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_last_name_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_last_name_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_name_too_long
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_phone_invalid
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_phone_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_phone_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_subtitle
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_title
import org.jetbrains.compose.resources.StringResource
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
    SavePasswordEffect(state.canSavePassword)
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
    var firstName by rememberSaveable { mutableStateOf(state.firstName) }
    var lastName by rememberSaveable { mutableStateOf(state.lastName) }
    var phone by rememberSaveable { mutableStateOf(state.phone) }
    var email by rememberSaveable { mutableStateOf(state.email) }
    var password by rememberSaveable { mutableStateOf("") }
    // Choosing a country may fill in its code. Without one there is nothing to take over: after a restart of the process the
    // fields know more than the new ViewModel.
    LaunchedEffect(state.countryCode) { if (state.countryCode != null) phone = state.phone }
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
        NameField(
            value = firstName,
            onValueChange = {
                firstName = it
                onIntent(SignUpIntent.FirstNameChanged(it))
            },
            label = stringResource(Res.string.sign_up_first_name_label),
            autofill = ContentType.PersonFirstName,
            errorText = state.firstNameError?.let {
                nameErrorText(it, Res.string.sign_up_first_name_required, state.maxNameLength)
            },
        )
        NameField(
            value = lastName,
            onValueChange = {
                lastName = it
                onIntent(SignUpIntent.LastNameChanged(it))
            },
            label = stringResource(Res.string.sign_up_last_name_label),
            autofill = ContentType.PersonLastName,
            errorText = state.lastNameError?.let {
                nameErrorText(it, Res.string.sign_up_last_name_required, state.maxNameLength)
            },
        )
        BirthDateField(state, onIntent)
        PlazaCountryField(
            countryCode = state.countryCode,
            label = stringResource(Res.string.sign_up_country_label),
            onSelect = { onIntent(SignUpIntent.CountrySelected(it)) },
            errorText = state.countryError?.let { stringResource(Res.string.sign_up_country_required) },
        )
        PlazaPhoneField(
            value = phone,
            onValueChange = {
                phone = it
                onIntent(SignUpIntent.PhoneChanged(it))
            },
            label = stringResource(Res.string.sign_up_phone_label),
            errorText = state.phoneError?.let { phoneErrorText(it) },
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
            errorText = state.passwordError?.let {
                newPasswordErrorText(it, state.minPasswordLength, state.maxPasswordLength)
            },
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
            onClick = { onIntent(SignUpIntent.LogInClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    autofill: ContentType,
    errorText: String?,
) {
    PlazaTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = Modifier.semantics { contentType = autofill },
        errorText = errorText,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun BirthDateField(state: SignUpUiState, onIntent: (SignUpIntent) -> Unit) {
    val date = state.birthDate
    PlazaDateField(
        epochDay = date?.epochDay,
        text = date?.let { PlazaStrings.longDate(it.day, it.month, it.year) }.orEmpty(),
        label = stringResource(Res.string.sign_up_birth_date_label),
        onSelect = { onIntent(SignUpIntent.BirthDateSelected(it)) },
        errorText = state.birthDateError?.let { birthDateErrorText(it, state.minAge) },
    )
}

@Composable
internal fun nameErrorText(error: PersonNameError, required: StringResource, maxLength: Int): String = when (error) {
    PersonNameError.Required -> stringResource(required)
    PersonNameError.TooLong -> stringResource(Res.string.sign_up_name_too_long, maxLength)
}

@Composable
internal fun birthDateErrorText(error: BirthDateError, minAge: Int): String = when (error) {
    BirthDateError.Required -> stringResource(Res.string.sign_up_birth_date_required)
    BirthDateError.InTheFuture -> stringResource(Res.string.sign_up_birth_date_future)
    BirthDateError.TooYoung -> stringResource(Res.string.sign_up_birth_date_too_young, minAge)
}

@Composable
internal fun phoneErrorText(error: PhoneError): String = when (error) {
    PhoneError.Required -> stringResource(Res.string.sign_up_phone_required)
    PhoneError.InvalidFormat -> stringResource(Res.string.sign_up_phone_invalid)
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
                firstName = "Olena",
                lastNameError = PersonNameError.Required,
                birthDateError = BirthDateError.TooYoung,
                countryCode = "UA",
                phone = "+38050123",
                phoneError = PhoneError.InvalidFormat,
                emailError = EmailError.InvalidFormat,
                passwordError = NewPasswordError.TooShort,
            ),
            onIntent = {},
        )
    }
}
