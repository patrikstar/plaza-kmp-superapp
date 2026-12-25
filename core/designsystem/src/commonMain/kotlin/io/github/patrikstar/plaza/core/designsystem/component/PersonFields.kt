package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_birth_date
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_birth_date_future
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_birth_date_required
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_birth_date_too_young
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_country
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_first_name
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_first_name_required
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_last_name
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_last_name_required
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_name_too_long
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_phone
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_phone_invalid
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_person_phone_required
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.presentation.person.BirthDateError
import io.github.patrikstar.plaza.core.presentation.person.BirthDateUi
import io.github.patrikstar.plaza.core.presentation.person.PersonNameError
import io.github.patrikstar.plaza.core.presentation.person.PhoneError
import org.jetbrains.compose.resources.stringResource

// What a person says about themselves. Sign-up and the profile ask it with the same fields (ADR-048).

/** @param maxLength for the text of [PersonNameError.TooLong]. */
@Composable
public fun FirstNameField(value: String, onValueChange: (String) -> Unit, error: PersonNameError?, maxLength: Int) {
    NameField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(Res.string.plaza_person_first_name),
        autofill = ContentType.PersonFirstName,
        errorText = error?.let {
            nameErrorText(it, stringResource(Res.string.plaza_person_first_name_required), maxLength)
        },
    )
}

/** @param maxLength for the text of [PersonNameError.TooLong]. */
@Composable
public fun LastNameField(value: String, onValueChange: (String) -> Unit, error: PersonNameError?, maxLength: Int) {
    NameField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(Res.string.plaza_person_last_name),
        autofill = ContentType.PersonLastName,
        errorText = error?.let {
            nameErrorText(it, stringResource(Res.string.plaza_person_last_name_required), maxLength)
        },
    )
}

@Composable
private fun NameField(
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

/** @param minAge for the text of [BirthDateError.TooYoung]. */
@Composable
public fun BirthDateField(date: BirthDateUi?, onSelect: (epochDay: Long) -> Unit, error: BirthDateError?, minAge: Int) {
    PlazaDateField(
        epochDay = date?.epochDay,
        text = date?.let { PlazaStrings.longDate(it.day, it.month, it.year) }.orEmpty(),
        label = PersonLabels.birthDate,
        onSelect = onSelect,
        errorText = error?.let { birthDateErrorText(it, minAge) },
    )
}

@Composable
public fun PersonPhoneField(
    value: String,
    onValueChange: (String) -> Unit,
    error: PhoneError?,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    PlazaPhoneField(
        value = value,
        onValueChange = onValueChange,
        label = PersonLabels.phone,
        errorText = error?.let { phoneErrorText(it) },
        imeAction = imeAction,
        keyboardActions = keyboardActions,
    )
}

/** The labels of the fields, for a page that shows the values. */
public object PersonLabels {
    public val birthDate: String
        @Composable get() = stringResource(Res.string.plaza_person_birth_date)

    /** Of residence. */
    public val country: String
        @Composable get() = stringResource(Res.string.plaza_person_country)

    public val phone: String
        @Composable get() = stringResource(Res.string.plaza_person_phone)
}

@Composable
private fun nameErrorText(error: PersonNameError, required: String, maxLength: Int): String = when (error) {
    PersonNameError.Required -> required
    PersonNameError.TooLong -> stringResource(Res.string.plaza_person_name_too_long, maxLength)
}

@Composable
private fun birthDateErrorText(error: BirthDateError, minAge: Int): String = when (error) {
    BirthDateError.Required -> stringResource(Res.string.plaza_person_birth_date_required)
    BirthDateError.InTheFuture -> stringResource(Res.string.plaza_person_birth_date_future)
    BirthDateError.TooYoung -> stringResource(Res.string.plaza_person_birth_date_too_young, minAge)
}

@Composable
private fun phoneErrorText(error: PhoneError): String = when (error) {
    PhoneError.Required -> stringResource(Res.string.plaza_person_phone_required)
    PhoneError.InvalidFormat -> stringResource(Res.string.plaza_person_phone_invalid)
}
