package io.github.patrikstar.plaza.feature.kyc.ui.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaDateField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycDateUi
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycDocumentType
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycField
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFieldError
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFormIntent
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFormUiState
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycFormViewModel
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycPhotoKind
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycPhotoUi
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycStep
import io.github.patrikstar.plaza.feature.kyc.ui.camera.PhotoCameraScreen
import io.github.patrikstar.plaza.feature.kyc.ui.resources.Res
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_retake
import io.github.patrikstar.plaza.feature.kyc.ui.resources.consent
import io.github.patrikstar.plaza.feature.kyc.ui.resources.country_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.currency_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.document_id_card
import io.github.patrikstar.plaza.feature.kyc.ui.resources.document_passport
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_document_expired
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_id_card_number
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_not_latin
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_passport_number
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_required
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_tax_number
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_too_long
import io.github.patrikstar.plaza.feature.kyc.ui.resources.error_too_young
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_birth_date
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_city
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_country
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_currency
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_document_expires_on
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_document_number
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_document_type
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_first_name
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_last_name
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_postal_code
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_street
import io.github.patrikstar.plaza.feature.kyc.ui.resources.field_tax_number
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_continue
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_edit
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_edit_step
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_loading
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_send
import io.github.patrikstar.plaza.feature.kyc.ui.resources.form_step
import io.github.patrikstar.plaza.feature.kyc.ui.resources.personal_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_back
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_front
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_missing
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_selfie
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_take
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photo_taken
import io.github.patrikstar.plaza.feature.kyc.ui.resources.photos_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.sandbox_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_address
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_currency
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_document
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_personal
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_photos
import io.github.patrikstar.plaza.feature.kyc.ui.resources.step_review
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun KycFormRoute(
    modifier: Modifier = Modifier,
    viewModel: KycFormViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    KycFormScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

/** System back walks the steps back like the app bar's arrow; from the first one it leaves the screen. */
@Composable
internal fun KycFormScreen(
    state: KycFormUiState,
    onIntent: (KycFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.step != KycStep.Personal || state.camera != null,
        onBackCompleted = { onIntent(KycFormIntent.BackClicked) },
    )
    state.camera?.let { kind ->
        PhotoCameraScreen(
            kind = kind,
            onConfirm = { onIntent(KycFormIntent.PhotoConfirmed(it)) },
            onBack = { onIntent(KycFormIntent.BackClicked) },
            modifier = modifier,
        )
        return
    }
    PlazaScreenScaffold(
        title = stringResource(state.step.title),
        modifier = modifier,
        onBack = { onIntent(KycFormIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.form_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            // A new step starts at its top, with its own fields.
            key(state.step) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
                ) {
                    Progress(state)
                    when (state.step) {
                        KycStep.Personal -> PersonalStep(state, onIntent)
                        KycStep.Document -> DocumentStep(state, onIntent)
                        KycStep.Photos -> PhotosStep(state, onIntent)
                        KycStep.Address -> AddressStep(state, onIntent)
                        KycStep.Currency -> CurrencyStep(state, onIntent)
                        KycStep.Review -> ReviewStep(state, onIntent)
                    }
                    PlazaButton(
                        text = stringResource(
                            if (state.step == KycStep.Review) Res.string.form_send else Res.string.form_continue,
                        ),
                        onClick = { onIntent(KycFormIntent.ContinueClicked) },
                        modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.sm),
                        enabled = state.canContinue,
                    )
                }
            }
        }
    }
}

@Composable
private fun Progress(state: KycFormUiState) {
    Caption(stringResource(Res.string.form_step, state.stepNumber, state.stepCount))
    LinearProgressIndicator(
        progress = { state.stepNumber.toFloat() / state.stepCount },
        // The text above says the same.
        modifier = Modifier.fillMaxWidth().padding(bottom = PlazaSpacing.xs).clearAndSetSemantics {},
        color = PlazaTheme.colors.brandPrimary,
        trackColor = PlazaTheme.colors.surfaceMuted,
    )
}

@Composable
private fun PersonalStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    Caption(stringResource(Res.string.sandbox_note))
    FormField(KycField.FirstName, state, onIntent, capitalization = KeyboardCapitalization.Words)
    FormField(KycField.LastName, state, onIntent, capitalization = KeyboardCapitalization.Words)
    Caption(stringResource(Res.string.personal_note))
    DateField(KycField.BirthDate, state, onIntent)
    FormField(KycField.TaxNumber, state, onIntent, KeyboardType.Number, imeAction = ImeAction.Done)
}

@Composable
private fun DocumentStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    SectionHeader(stringResource(Res.string.field_document_type))
    Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        KycDocumentType.entries.forEach { type ->
            PlazaFilterChip(
                selected = type == state.documentType,
                onClick = { onIntent(KycFormIntent.DocumentTypeSelected(type)) },
                label = { Text(documentTypeText(type)) },
            )
        }
    }
    FormField(
        field = KycField.DocumentNumber,
        state = state,
        onIntent = onIntent,
        keyboardType = if (state.documentType == KycDocumentType.IdCard) KeyboardType.Number else KeyboardType.Ascii,
        capitalization = KeyboardCapitalization.Characters,
        imeAction = ImeAction.Done,
    )
    DateField(KycField.DocumentExpiresOn, state, onIntent)
}

@Composable
private fun PhotosStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    Caption(stringResource(Res.string.photos_note))
    state.photos.forEach { photo -> PhotoCard(photo, onClick = { onIntent(KycFormIntent.PhotoClicked(photo.kind)) }) }
}

@Composable
private fun PhotoCard(photo: KycPhotoUi, onClick: () -> Unit) {
    val title = stringResource(photo.kind.title)
    val action = stringResource(if (photo.isTaken) Res.string.camera_retake else Res.string.photo_take)
    PlazaCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = PlazaTheme.typography.title)
                when {
                    photo.isTaken -> Caption(stringResource(Res.string.photo_taken))
                    photo.isMissing -> Text(
                        stringResource(Res.string.photo_missing),
                        style = PlazaTheme.typography.caption,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            TextButton(
                onClick = onClick,
                // Every card has the same button: a screen reader says which photo it is for.
                modifier = Modifier.semantics { contentDescription = "$action: $title" },
            ) { Text(action) }
        }
    }
}

@Composable
private fun AddressStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    PlazaTextField(
        value = PlazaStrings.countryName(state.countryCode),
        onValueChange = {},
        label = stringResource(Res.string.field_country),
        readOnly = true,
    )
    Caption(stringResource(Res.string.country_note))
    FormField(KycField.City, state, onIntent, capitalization = KeyboardCapitalization.Words)
    FormField(KycField.Street, state, onIntent, capitalization = KeyboardCapitalization.Words)
    FormField(KycField.PostalCode, state, onIntent, imeAction = ImeAction.Done)
}

@Composable
private fun CurrencyStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    SectionHeader(stringResource(Res.string.field_currency))
    Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        state.currencies.forEach { code ->
            PlazaFilterChip(
                selected = code == state.currencyCode,
                onClick = { onIntent(KycFormIntent.CurrencySelected(code)) },
                label = { Text(code) },
            )
        }
    }
    Caption(stringResource(Res.string.currency_note))
}

@Composable
private fun ReviewStep(state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    ReviewCard(KycStep.Personal, onIntent) {
        TextLine(KycField.FirstName, state)
        TextLine(KycField.LastName, state)
        DateLine(KycField.BirthDate, state)
        TextLine(KycField.TaxNumber, state)
    }
    ReviewCard(KycStep.Document, onIntent) {
        ReviewLine(KycField.DocumentType, documentTypeText(state.documentType))
        TextLine(KycField.DocumentNumber, state)
        DateLine(KycField.DocumentExpiresOn, state)
    }
    ReviewCard(KycStep.Photos, onIntent) {
        state.photos.forEach { ReviewLine(stringResource(it.kind.title), stringResource(Res.string.photo_taken)) }
    }
    ReviewCard(KycStep.Address, onIntent) {
        ReviewLine(stringResource(Res.string.field_country), PlazaStrings.countryName(state.countryCode))
        TextLine(KycField.City, state)
        TextLine(KycField.Street, state)
        TextLine(KycField.PostalCode, state)
    }
    ReviewCard(KycStep.Currency, onIntent) { ReviewLine(KycField.Currency, state.currencyCode) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = state.hasConsent,
                role = Role.Checkbox,
                onValueChange = { onIntent(KycFormIntent.ConsentChanged(it)) },
            )
            .padding(vertical = PlazaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = state.hasConsent, onCheckedChange = null)
        Text(stringResource(Res.string.consent), style = PlazaTheme.typography.body)
    }
}

/**
 * Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. Not saveable:
 * personal data stays out of the saved instance state, and the ViewModel has the text after a rotation.
 */
@Composable
private fun FormField(
    field: KycField,
    state: KycFormUiState,
    onIntent: (KycFormIntent) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    imeAction: ImeAction = ImeAction.Next,
) {
    var text by remember { mutableStateOf(state.text(field)) }
    PlazaTextField(
        value = text,
        onValueChange = {
            text = it
            onIntent(KycFormIntent.TextChanged(field, it))
        },
        label = stringResource(field.label),
        errorText = state.errors[field]?.let { errorText(it) },
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
    )
}

@Composable
private fun DateField(field: KycField, state: KycFormUiState, onIntent: (KycFormIntent) -> Unit) {
    val date = state.dates[field]
    PlazaDateField(
        epochDay = date?.epochDay,
        text = date?.let { dateText(it) }.orEmpty(),
        label = stringResource(field.label),
        errorText = state.errors[field]?.let { errorText(it) },
        onSelect = { onIntent(KycFormIntent.DateSelected(field, it)) },
    )
}

@Composable
private fun ReviewCard(step: KycStep, onIntent: (KycFormIntent) -> Unit, content: @Composable () -> Unit) {
    val title = stringResource(step.title)
    val editLabel = stringResource(Res.string.form_edit_step, title)
    PlazaCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), style = PlazaTheme.typography.title)
            TextButton(
                onClick = { onIntent(KycFormIntent.EditClicked(step)) },
                modifier = Modifier.semantics { contentDescription = editLabel },
            ) { Text(stringResource(Res.string.form_edit)) }
        }
        content()
    }
}

@Composable
private fun TextLine(field: KycField, state: KycFormUiState) = ReviewLine(field, state.text(field))

@Composable
private fun dateText(date: KycDateUi): String = PlazaStrings.longDate(date.day, date.month, date.year)

@Composable
private fun DateLine(field: KycField, state: KycFormUiState) =
    ReviewLine(field, state.dates[field]?.let { dateText(it) }.orEmpty())

@Composable
private fun ReviewLine(field: KycField, value: String) = ReviewLine(stringResource(field.label), value)

@Composable
private fun ReviewLine(label: String, value: String) {
    Column(Modifier.padding(vertical = PlazaSpacing.xxs)) {
        Text(
            label,
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
        Text(value, style = PlazaTheme.typography.body)
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
}

@Composable
private fun documentTypeText(type: KycDocumentType): String = stringResource(
    when (type) {
        KycDocumentType.IdCard -> Res.string.document_id_card
        KycDocumentType.Passport -> Res.string.document_passport
    },
)

@Composable
private fun errorText(error: KycFieldError): String = stringResource(
    when (error) {
        KycFieldError.Required -> Res.string.error_required
        KycFieldError.TooLong -> Res.string.error_too_long
        KycFieldError.NotLatin -> Res.string.error_not_latin
        KycFieldError.TaxNumberFormat -> Res.string.error_tax_number
        KycFieldError.IdCardNumberFormat -> Res.string.error_id_card_number
        KycFieldError.PassportNumberFormat -> Res.string.error_passport_number
        KycFieldError.TooYoung -> Res.string.error_too_young
        KycFieldError.DocumentExpired -> Res.string.error_document_expired
    },
)

private val KycStep.title: StringResource
    get() = when (this) {
        KycStep.Personal -> Res.string.step_personal
        KycStep.Document -> Res.string.step_document
        KycStep.Photos -> Res.string.step_photos
        KycStep.Address -> Res.string.step_address
        KycStep.Currency -> Res.string.step_currency
        KycStep.Review -> Res.string.step_review
    }

internal val KycPhotoKind.title: StringResource
    get() = when (this) {
        KycPhotoKind.DocumentFront -> Res.string.photo_front
        KycPhotoKind.DocumentBack -> Res.string.photo_back
        KycPhotoKind.Selfie -> Res.string.photo_selfie
    }

private val KycField.label: StringResource
    get() = when (this) {
        KycField.FirstName -> Res.string.field_first_name
        KycField.LastName -> Res.string.field_last_name
        KycField.BirthDate -> Res.string.field_birth_date
        KycField.TaxNumber -> Res.string.field_tax_number
        KycField.DocumentType -> Res.string.field_document_type
        KycField.DocumentNumber -> Res.string.field_document_number
        KycField.DocumentExpiresOn -> Res.string.field_document_expires_on
        KycField.City -> Res.string.field_city
        KycField.Street -> Res.string.field_street
        KycField.PostalCode -> Res.string.field_postal_code
        KycField.Currency -> Res.string.field_currency
    }

private val previewState = KycFormUiState(
    isLoading = false,
    texts = mapOf(
        KycField.FirstName to "Olena",
        KycField.LastName to "Koval",
        KycField.TaxNumber to "1234567890",
        KycField.DocumentNumber to "123456789",
        KycField.City to "Lviv",
        KycField.Street to "Rynok 1",
        KycField.PostalCode to "79000",
    ),
    dates = mapOf(KycField.BirthDate to KycDateUi(7_669, 1990, 12, 31)),
    photos = KycPhotoKind.entries.map { KycPhotoUi(it, isTaken = it != KycPhotoKind.Selfie) },
    countryCode = "UA",
    currencyCode = "EUR",
)

@Preview
@Composable
private fun KycFormPersonalPreview() {
    PlazaTheme(darkTheme = false) {
        KycFormScreen(
            state = previewState.copy(errors = mapOf(KycField.TaxNumber to KycFieldError.TaxNumberFormat)),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun KycFormPhotosPreview() {
    PlazaTheme(darkTheme = false) { KycFormScreen(previewState.copy(step = KycStep.Photos), onIntent = {}) }
}

@Preview
@Composable
private fun KycFormReviewPreview() {
    PlazaTheme(darkTheme = true) { KycFormScreen(previewState.copy(step = KycStep.Review), onIntent = {}) }
}
