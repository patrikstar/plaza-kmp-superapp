package io.github.patrikstar.plaza.feature.subscriptions.ui.form

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaDateField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.effect.ObserveEffects
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.subscriptions.presentation.BillingPeriodUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemReasonUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ProblemUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionCategoryUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.CardItem
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.FormDate
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormDialog
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormEffect
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormUiState
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionFormViewModel
import io.github.patrikstar.plaza.feature.subscriptions.presentation.form.SubscriptionNameError
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.ui.ServiceMark
import io.github.patrikstar.plaza.feature.subscriptions.ui.categoryText
import io.github.patrikstar.plaza.feature.subscriptions.ui.periodChoiceText
import io.github.patrikstar.plaza.feature.subscriptions.ui.problemText
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_add
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_amount
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_none
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_note
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_off
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_unusable_body
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_unusable_ok
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_card_unusable_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_category
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_currency
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_date_out_of_range
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_first_on
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_leave_body
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_leave_confirm
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_leave_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_loading
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_name
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_name_required
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_name_too_long
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_period
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_remove
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_remove_body
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_remove_confirm
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_remove_title
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_save
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_title_edit
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.form_title_new
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun SubscriptionFormRoute(
    route: SubscriptionsRoute.Form,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionFormViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            SubscriptionFormEffect.ScrollToTop -> scroll.animateScrollTo(0)
        }
    }

    SubscriptionFormScreen(state, scroll, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is SubscriptionFormDialog) FormDialog(dialog, viewModel::onIntent, onDismiss)
        },
    )
}

@Composable
private fun FormDialog(
    dialog: SubscriptionFormDialog,
    onIntent: (SubscriptionFormIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        is SubscriptionFormDialog.ConfirmRemove -> ConfirmDialog(
            title = stringResource(Res.string.form_remove_title, dialog.name),
            body = stringResource(Res.string.form_remove_body),
            confirmText = stringResource(Res.string.form_remove_confirm),
            onConfirm = {
                onDismiss()
                onIntent(SubscriptionFormIntent.RemoveConfirmed)
            },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        SubscriptionFormDialog.ConfirmLeave -> ConfirmDialog(
            title = stringResource(Res.string.form_leave_title),
            body = stringResource(Res.string.form_leave_body),
            confirmText = stringResource(Res.string.form_leave_confirm),
            onConfirm = { onIntent(SubscriptionFormIntent.LeaveConfirmed) },
            onDismiss = onDismiss,
            isDestructive = true,
        )
        SubscriptionFormDialog.CardUnusable -> ConfirmDialog(
            title = stringResource(Res.string.form_card_unusable_title),
            body = stringResource(Res.string.form_card_unusable_body),
            confirmText = stringResource(Res.string.form_card_unusable_ok),
            onConfirm = onDismiss,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun SubscriptionFormScreen(
    state: SubscriptionFormUiState,
    scroll: ScrollState,
    onIntent: (SubscriptionFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(if (state.isEditing) Res.string.form_title_edit else Res.string.form_title_new),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
        onBack = { onIntent(SubscriptionFormIntent.BackClicked) },
        actionBar = if (state.isLoading) {
            null
        } else {
            {
                PlazaButton(
                    text = stringResource(if (state.isEditing) Res.string.form_save else Res.string.form_add),
                    onClick = { onIntent(SubscriptionFormIntent.SaveClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.form_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scroll)
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                Fields(state, onIntent)
                if (state.isEditing) {
                    PlazaButton(
                        text = stringResource(Res.string.form_remove),
                        onClick = { onIntent(SubscriptionFormIntent.RemoveClicked) },
                        modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.md),
                        style = PlazaButtonStyle.Secondary,
                    )
                }
            }
        }
    }
    // The system's back asks before it loses anything, as the arrow does.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasChanges,
        onBackCompleted = { onIntent(SubscriptionFormIntent.BackClicked) },
    )
}

@Composable
private fun Fields(state: SubscriptionFormUiState, onIntent: (SubscriptionFormIntent) -> Unit) {
    if (state.mark != null) {
        ServiceMark(state.name, state.mark, Modifier.padding(bottom = PlazaSpacing.xs))
    }
    FormField(
        initialText = state.name,
        label = stringResource(Res.string.form_name),
        errorText = when (state.nameError) {
            SubscriptionNameError.Required -> stringResource(Res.string.form_name_required)
            SubscriptionNameError.TooLong -> stringResource(Res.string.form_name_too_long)
            null -> null
        },
        keyboardOptions =
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        onChange = { onIntent(SubscriptionFormIntent.NameChanged(it)) },
    )
    FormField(
        initialText = state.amount,
        label = stringResource(Res.string.form_amount),
        errorText = state.amountError?.let { PlazaStrings.amountInputError(it) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        suffix = state.currencyCode,
        onChange = { onIntent(SubscriptionFormIntent.AmountChanged(it)) },
    )
    Choice(
        title = stringResource(Res.string.form_currency),
        options = state.currencies,
        selected = state.currencyCode,
        text = { it },
        onSelect = { onIntent(SubscriptionFormIntent.CurrencySelected(it)) },
    )
    Choice(
        title = stringResource(Res.string.form_period),
        options = BillingPeriodUi.entries,
        selected = state.period,
        text = { periodChoiceText(it) },
        onSelect = { onIntent(SubscriptionFormIntent.PeriodSelected(it)) },
    )
    PlazaDateField(
        epochDay = state.firstOn?.epochDay,
        text = state.firstOn?.let { PlazaStrings.longDate(it.day, it.month, it.year) }.orEmpty(),
        label = stringResource(Res.string.form_first_on),
        onSelect = { onIntent(SubscriptionFormIntent.FirstDaySelected(it)) },
        modifier = Modifier.padding(top = PlazaSpacing.md),
        errorText = if (state.isDateOutOfRange) stringResource(Res.string.form_date_out_of_range) else null,
    )
    state.cards?.let { Paying(it, state.cardId, state.problem, onIntent) }
    Choice(
        title = stringResource(Res.string.form_category),
        options = SubscriptionCategoryUi.entries,
        selected = state.category,
        text = { categoryText(it) },
        onSelect = { onIntent(SubscriptionFormIntent.CategorySelected(it)) },
    )
}

@Composable
private fun Paying(
    cards: List<CardItem>,
    cardId: String?,
    problem: ProblemUi?,
    onIntent: (SubscriptionFormIntent) -> Unit,
) {
    val none = stringResource(Res.string.form_card_off)
    Choice(
        title = stringResource(Res.string.form_card),
        options = listOf(null) + cards,
        selected = cards.firstOrNull { it.id == cardId },
        text = { card -> if (card == null) none else listOfNotNull(card.name, card.number).joinToString(" ") },
        onSelect = { onIntent(SubscriptionFormIntent.CardSelected(it?.id)) },
    )
    if (problem != null) {
        Text(problemText(problem), style = PlazaTheme.typography.body, color = PlazaTheme.colors.statusWarning)
    }
    Text(
        text = stringResource(if (cards.isEmpty()) Res.string.form_card_none else Res.string.form_card_note),
        modifier = Modifier.padding(start = PlazaSpacing.xxs),
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
    )
}

@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    SectionHeader(title)
    PlazaChipRow {
        options.forEach { option -> PlazaFilterChip(text(option), option == selected) { onSelect(option) } }
    }
}

/** Local text state, as in the other forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun FormField(
    initialText: String,
    label: String,
    errorText: String?,
    keyboardOptions: KeyboardOptions,
    onChange: (String) -> Unit,
    suffix: String? = null,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    PlazaTextField(
        value = text,
        onValueChange = {
            text = it
            onChange(it)
        },
        label = label,
        errorText = errorText,
        suffix = suffix,
        keyboardOptions = keyboardOptions,
    )
}

@Preview
@Composable
private fun SubscriptionFormPreview() {
    PlazaTheme(darkTheme = true) {
        SubscriptionFormScreen(
            state = SubscriptionFormUiState(
                isLoading = false,
                isEditing = true,
                mark = ServiceMarkUi("netflix", 0xE50914),
                name = "Netflix",
                currencyCode = "EUR",
                currencies = listOf("UAH", "EUR", "USD"),
                firstOn = FormDate(epochDay = 20_813, day = 26, month = 12, year = 2026),
                category = SubscriptionCategoryUi.Entertainment,
                cards = listOf(CardItem("1", "•••• 4193", name = null), CardItem("2", "•••• 7708", name = "Online")),
                cardId = "1",
                problem = ProblemUi(ProblemReasonUi.CardFrozen, isRetried = true),
                amountError = AmountInputError.Required,
            ),
            scroll = rememberScrollState(),
            onIntent = {},
        )
    }
}
