package io.github.patrikstar.plaza.feature.marketplace.ui.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.effect.ObserveEffects
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.MessageDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.FormPhoto
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingField
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFieldError
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormEffect
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormUiState
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.ui.categoryText
import io.github.patrikstar.plaza.feature.marketplace.ui.conditionText
import io.github.patrikstar.plaza.feature.marketplace.ui.photo.PhotoPicker
import io.github.patrikstar.plaza.feature.marketplace.ui.photo.rememberPhotoPicker
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.condition
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_currency
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_account_needed_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_account_needed_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_category_required
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_city
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_description
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_leave_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_leave_confirm
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_leave_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_price
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_publish
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_required
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_save
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_title_edit
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_title_label
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_title_new
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_too_long
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_too_many_photos_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_too_many_photos_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_unreadable_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_unreadable_title
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_loading
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_reserved_body
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_reserved_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ListingFormRoute(
    route: MarketplaceRoute.Form,
    modifier: Modifier = Modifier,
    viewModel: ListingFormViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val picker = rememberPhotoPicker { photos, unreadable ->
        viewModel.onIntent(ListingFormIntent.PhotosPicked(photos, unreadable))
    }

    val scroll = rememberFormScroll()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is ListingFormEffect.FieldNeedsFixing -> scroll.show(effect.field)
        }
    }

    ListingFormScreen(state, picker, scroll, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is ListingFormDialog) FormDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun FormDialog(dialog: ListingFormDialog, onIntent: (ListingFormIntent) -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        is ListingFormDialog.AccountNeeded -> MessageDialog(
            title = stringResource(Res.string.form_account_needed_title, dialog.currencyCode),
            body = stringResource(Res.string.form_account_needed_body),
            onDismiss = onDismiss,
        )
        ListingFormDialog.Reserved -> MessageDialog(
            title = stringResource(Res.string.listing_reserved_title),
            body = stringResource(Res.string.listing_reserved_body),
            onDismiss = onDismiss,
        )
        ListingFormDialog.PhotosUnreadable -> MessageDialog(
            title = stringResource(Res.string.form_unreadable_title),
            body = stringResource(Res.string.form_unreadable_body),
            onDismiss = onDismiss,
        )
        is ListingFormDialog.TooManyPhotos -> MessageDialog(
            title = stringResource(Res.string.form_too_many_photos_title),
            body = stringResource(Res.string.form_too_many_photos_body, dialog.max),
            onDismiss = onDismiss,
        )
        ListingFormDialog.ConfirmLeave -> ConfirmDialog(
            title = stringResource(Res.string.form_leave_title),
            body = stringResource(Res.string.form_leave_body),
            confirmText = stringResource(Res.string.form_leave_confirm),
            onConfirm = { onIntent(ListingFormIntent.LeaveConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
    }
}

@Composable
internal fun ListingFormScreen(
    state: ListingFormUiState,
    picker: PhotoPicker,
    scroll: FormScroll,
    onIntent: (ListingFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(if (state.isEditing) Res.string.form_title_edit else Res.string.form_title_new),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(ListingFormIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(if (state.isEditing) Res.string.form_save else Res.string.form_publish),
                    onClick = { onIntent(ListingFormIntent.SaveClicked) },
                    modifier = Modifier.weight(1f),
                    enabled = !picker.isReading,
                )
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.listing_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scroll.state)
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                FormPhotos(state, picker, onIntent, Modifier.formField(scroll, ListingField.Photos))
                Fields(state, scroll, onIntent)
            }
        }
    }
    // The system's back asks before it loses anything, as the arrow does.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasChanges,
        onBackCompleted = { onIntent(ListingFormIntent.BackClicked) },
    )
}

@Composable
private fun Fields(
    state: ListingFormUiState,
    scroll: FormScroll,
    onIntent: (ListingFormIntent) -> Unit,
) {
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
    FormField(
        state = state,
        field = ListingField.Title,
        initialText = state.title,
        label = stringResource(Res.string.form_title_label),
        onIntent = onIntent,
        keyboardOptions = sentences,
        modifier = Modifier.formField(scroll, ListingField.Title),
    )
    FormField(
        state = state,
        field = ListingField.Description,
        initialText = state.descriptionText,
        label = stringResource(Res.string.form_description),
        onIntent = onIntent,
        // No "next": the key starts a new line.
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.formField(scroll, ListingField.Description),
        minLines = 4,
        maxLines = 10,
    )
    FormField(
        state = state,
        field = ListingField.Price,
        initialText = state.price,
        label = stringResource(Res.string.form_price),
        onIntent = onIntent,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = Modifier.formField(scroll, ListingField.Price),
        suffix = state.currencyCode,
    )
    SectionHeader(stringResource(Res.string.filters_currency))
    PlazaChipRow {
        state.currencies.forEach { code ->
            PlazaFilterChip(code, code == state.currencyCode) { onIntent(ListingFormIntent.CurrencySelected(code)) }
        }
    }
    Column(
        modifier = Modifier.formField(scroll, ListingField.Category),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        SectionHeader(stringResource(Res.string.category))
        PlazaChipRow {
            CategoryUi.entries.forEach { category ->
                PlazaFilterChip(categoryText(category), category == state.category) {
                    onIntent(ListingFormIntent.CategorySelected(category))
                }
            }
        }
        if (ListingField.Category in state.errors) FormError(stringResource(Res.string.form_category_required))
    }
    SectionHeader(stringResource(Res.string.condition))
    PlazaChipRow {
        ConditionUi.entries.forEach { condition ->
            PlazaFilterChip(conditionText(condition), condition == state.condition) {
                onIntent(ListingFormIntent.ConditionSelected(condition))
            }
        }
    }
    FormField(
        state = state,
        field = ListingField.City,
        initialText = state.city,
        label = stringResource(Res.string.form_city),
        onIntent = onIntent,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier.formField(scroll, ListingField.City).padding(top = PlazaSpacing.md),
    )
}

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun FormField(
    state: ListingFormUiState,
    field: ListingField,
    initialText: String,
    label: String,
    onIntent: (ListingFormIntent) -> Unit,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    minLines: Int = 1,
    maxLines: Int = 1,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    PlazaTextField(
        value = text,
        onValueChange = {
            text = it
            onIntent(ListingFormIntent.TextChanged(field, it))
        },
        label = label,
        modifier = modifier,
        errorText = state.errors[field]?.let { errorText(it) },
        suffix = suffix,
        keyboardOptions = keyboardOptions,
        minLines = minLines,
        maxLines = maxLines,
    )
}

@Composable
internal fun FormError(text: String) {
    Text(text, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.amountNegative)
}

@Composable
private fun errorText(error: ListingFieldError): String = when (error) {
    ListingFieldError.Required -> stringResource(Res.string.form_required)
    ListingFieldError.TooLong -> stringResource(Res.string.form_too_long)
    ListingFieldError.AmountFormat -> PlazaStrings.amountInputError(AmountInputError.InvalidFormat)
    ListingFieldError.AmountTooPrecise -> PlazaStrings.amountInputError(AmountInputError.TooManyFractionDigits)
    ListingFieldError.AmountNotPositive -> PlazaStrings.amountInputError(AmountInputError.NotPositive)
    ListingFieldError.AmountTooLarge -> PlazaStrings.amountInputError(AmountInputError.TooLarge)
}

@Preview
@Composable
private fun ListingFormPreview() {
    PlazaTheme(darkTheme = false) {
        ListingFormScreen(
            state = ListingFormUiState(
                photos = listOf(FormPhoto.Published("1", ""), FormPhoto.Published("2", "")),
                maxPhotos = 8,
                title = "City bike with a basket",
                currencyCode = "UAH",
                currencies = listOf("UAH", "EUR", "USD"),
                errors = mapOf(
                    ListingField.Price to ListingFieldError.Required,
                    ListingField.Category to ListingFieldError.Required,
                ),
            ),
            picker = PhotoPicker(isReading = false, open = {}),
            scroll = rememberFormScroll(),
            onIntent = {},
        )
    }
}
