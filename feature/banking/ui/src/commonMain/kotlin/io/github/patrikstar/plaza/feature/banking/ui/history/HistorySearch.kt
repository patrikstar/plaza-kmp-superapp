package io.github.patrikstar.plaza.feature.banking.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSearchField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryIntent
import io.github.patrikstar.plaza.feature.banking.presentation.history.AccountHistoryUiState
import io.github.patrikstar.plaza.feature.banking.presentation.history.AmountFormUi
import io.github.patrikstar.plaza.feature.banking.presentation.history.PeriodUi
import io.github.patrikstar.plaza.feature.banking.ui.amountRangeText
import io.github.patrikstar.plaza.feature.banking.ui.periodText
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_amount
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_amount_from
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_amount_reversed
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_amount_to
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_apply
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_clear
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_period
import io.github.patrikstar.plaza.feature.banking.ui.resources.search_placeholder
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Local text state, as in the forms: a field whose value lags behind the keyboard drops characters. */
@Composable
internal fun HistorySearchField(state: AccountHistoryUiState, onIntent: (AccountHistoryIntent) -> Unit) {
    var text by rememberSaveable { mutableStateOf(state.searchText) }
    PlazaSearchField(
        value = text,
        onValueChange = {
            text = it
            onIntent(AccountHistoryIntent.SearchTextChanged(it))
        },
        placeholder = stringResource(Res.string.search_placeholder),
    )
}

/** Opens the days to search in; shows them once picked. */
@Composable
internal fun PeriodChip(period: PeriodUi?, onIntent: (AccountHistoryIntent) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    PlazaFilterChip(
        selected = period != null,
        onClick = { isPicking = true },
        label = { Text(period?.let { periodText(it) } ?: stringResource(Res.string.search_period)) },
    )
    if (isPicking) PeriodPicker(period, onIntent, onClose = { isPicking = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodPicker(period: PeriodUi?, onIntent: (AccountHistoryIntent) -> Unit, onClose: () -> Unit) {
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = period?.from?.epochDay?.times(MILLIS_PER_DAY),
        initialSelectedEndDateMillis = period?.to?.epochDay?.times(MILLIS_PER_DAY),
    )
    val dateFormatter = remember { DatePickerDefaults.dateFormatter() }
    val from = picker.selectedStartDateMillis?.floorDiv(MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    if (from != null) {
                        // Only the first day picked: that one day.
                        val to = picker.selectedEndDateMillis?.floorDiv(MILLIS_PER_DAY) ?: from
                        onIntent(AccountHistoryIntent.PeriodSelected(from, to))
                    }
                    onClose()
                },
                enabled = from != null,
            ) { Text(stringResource(Res.string.search_apply)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onIntent(AccountHistoryIntent.PeriodCleared)
                    onClose()
                },
                enabled = period != null,
            ) { Text(stringResource(Res.string.search_clear)) }
        },
    ) {
        // The dialog gives its buttons what the picker leaves: without a weight a long calendar pushes them out.
        DateRangePicker(
            state = picker,
            dateFormatter = dateFormatter,
            modifier = Modifier.weight(1f),
            title = {
                Text(
                    text = stringResource(Res.string.search_period),
                    modifier = Modifier.padding(start = PlazaSpacing.lg, top = PlazaSpacing.md),
                    style = PlazaTheme.typography.caption,
                )
            },
            headline = {
                // The default size breaks the Ukrainian "Дата завершення" in the middle of a word.
                ProvideTextStyle(PlazaTheme.typography.body) {
                    DateRangePickerDefaults.DateRangePickerHeadline(
                        selectedStartDateMillis = picker.selectedStartDateMillis,
                        selectedEndDateMillis = picker.selectedEndDateMillis,
                        displayMode = picker.displayMode,
                        dateFormatter = dateFormatter,
                        modifier = Modifier.padding(start = PlazaSpacing.lg, bottom = PlazaSpacing.sm),
                    )
                }
            },
        )
    }
}

/** Opens the "Amount" sheet; shows the range once set. */
@Composable
internal fun AmountChip(state: AccountHistoryUiState, onIntent: (AccountHistoryIntent) -> Unit) {
    PlazaFilterChip(
        selected = state.amountRange != null,
        onClick = { onIntent(AccountHistoryIntent.AmountClicked) },
        label = { Text(state.amountRange?.let { amountRangeText(it) } ?: stringResource(Res.string.search_amount)) },
    )
}

/**
 * A sheet of this screen and not a `ModalRoute` (ADR-018): it edits the screen's own filter, there is no result to pass.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AmountSheet(
    form: AmountFormUi,
    canClear: Boolean,
    onIntent: (AccountHistoryIntent) -> Unit,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()

    /** Slides the sheet away, then removes it. */
    fun close(intent: AccountHistoryIntent) {
        scope.launch { sheet.hide() }.invokeOnCompletion { onIntent(intent) }
    }
    ModalBottomSheet(
        onDismissRequest = { onIntent(AccountHistoryIntent.AmountDismissed) },
        sheetState = sheet,
        containerColor = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        AmountFormContent(
            form = form,
            onIntent = onIntent,
            onApply = { close(AccountHistoryIntent.AmountApplied) },
            onCancel = { close(AccountHistoryIntent.AmountDismissed) },
            onClear = if (canClear) ({ close(AccountHistoryIntent.AmountCleared) }) else null,
        )
    }
}

@Composable
private fun AmountFormContent(
    form: AmountFormUi,
    onIntent: (AccountHistoryIntent) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onClear: (() -> Unit)?,
) {
    var from by rememberSaveable { mutableStateOf(form.from) }
    var to by rememberSaveable { mutableStateOf(form.to) }
    val reversed = if (form.isReversed) stringResource(Res.string.search_amount_reversed) else null
    Column(Modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.search_amount),
            onCancel = onCancel,
            confirmText = stringResource(Res.string.search_apply),
            onConfirm = onApply,
            confirmEnabled = form.canApply,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PlazaSpacing.md)
                .padding(bottom = PlazaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            PlazaTextField(
                value = from,
                onValueChange = {
                    from = it
                    onIntent(AccountHistoryIntent.AmountFromChanged(it))
                },
                label = stringResource(Res.string.search_amount_from),
                suffix = form.currencyCode,
                errorText = form.fromError?.let { PlazaStrings.amountInputError(it) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            )
            PlazaTextField(
                value = to,
                onValueChange = {
                    to = it
                    onIntent(AccountHistoryIntent.AmountToChanged(it))
                },
                label = stringResource(Res.string.search_amount_to),
                suffix = form.currencyCode,
                errorText = form.toError?.let { PlazaStrings.amountInputError(it) } ?: reversed,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            )
            if (onClear != null) TextButton(onClick = onClear) { Text(stringResource(Res.string.search_clear)) }
        }
    }
}

/** Date pickers count in UTC milliseconds, the ViewModel in days. */
private const val MILLIS_PER_DAY = 86_400_000L

@Preview
@Composable
private fun AmountFormPreview() {
    PlazaTheme(darkTheme = true) {
        AmountFormContent(AmountFormUi("200", "300", "UAH"), onIntent = {}, onApply = {}, onCancel = {}, onClear = {})
    }
}

@Preview
@Composable
private fun AmountFormReversedPreview() {
    PlazaTheme(darkTheme = false) {
        AmountFormContent(
            form = AmountFormUi("300", "200", "UAH", isReversed = true),
            onIntent = {},
            onApply = {},
            onCancel = {},
            onClear = null,
        )
    }
}
