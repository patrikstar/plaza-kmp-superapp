package io.github.patrikstar.plaza.feature.marketplace.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.PlazaModalSheet
import io.github.patrikstar.plaza.core.designsystem.window.rememberPlazaSheetState
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FiltersFormUi
import io.github.patrikstar.plaza.feature.marketplace.ui.TextChip
import io.github.patrikstar.plaza.feature.marketplace.ui.conditionText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.condition
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_any
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_apply
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_cheapest
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_clear
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_currency
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_currency_hint
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_newest
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_order
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_price_from
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_price_reversed
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.filters_price_to
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** A sheet of this screen and not a `ModalRoute` (ADR-018): it edits the screen's own filters. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FiltersSheet(form: FiltersFormUi, canClear: Boolean, onIntent: (FeedIntent) -> Unit) {
    val sheet = rememberPlazaSheetState()
    val scope = rememberCoroutineScope()

    /** Slides the sheet away, then removes it. */
    fun close(intent: FeedIntent) {
        scope.launch { sheet.hide() }.invokeOnCompletion { onIntent(intent) }
    }
    PlazaModalSheet(onDismissRequest = { onIntent(FeedIntent.FiltersDismissed) }, sheetState = sheet) {
        FiltersContent(
            form = form,
            onIntent = onIntent,
            onApply = { close(FeedIntent.FiltersApplied) },
            onCancel = { close(FeedIntent.FiltersDismissed) },
            onClear = if (canClear) ({ close(FeedIntent.FiltersCleared) }) else null,
        )
    }
}

@Composable
private fun FiltersContent(
    form: FiltersFormUi,
    onIntent: (FeedIntent) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onClear: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.filters),
            onCancel = onCancel,
            confirmText = stringResource(Res.string.filters_apply),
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
            val any = stringResource(Res.string.filters_any)
            SectionHeader(stringResource(Res.string.condition))
            PlazaChipRow {
                TextChip(any, form.condition == null) { onIntent(FeedIntent.ConditionSelected(null)) }
                ConditionUi.entries.forEach { condition ->
                    TextChip(conditionText(condition), form.condition == condition) {
                        onIntent(FeedIntent.ConditionSelected(condition))
                    }
                }
            }
            SectionHeader(stringResource(Res.string.filters_currency))
            PlazaChipRow {
                TextChip(any, form.currencyCode == null) { onIntent(FeedIntent.CurrencySelected(null)) }
                form.currencies.forEach { code ->
                    TextChip(code, form.currencyCode == code) { onIntent(FeedIntent.CurrencySelected(code)) }
                }
            }
            val currencyCode = form.currencyCode
            if (currencyCode == null) {
                Text(
                    stringResource(Res.string.filters_currency_hint),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            } else {
                PriceFilters(form, currencyCode, onIntent)
            }
            if (onClear != null) TextButton(onClick = onClear) { Text(stringResource(Res.string.filters_clear)) }
        }
    }
}

/** Local text state, as in the forms: a field whose value lags behind the keyboard drops characters. */
@Composable
private fun PriceFilters(form: FiltersFormUi, currencyCode: String, onIntent: (FeedIntent) -> Unit) {
    var min by rememberSaveable { mutableStateOf(form.minPrice) }
    var max by rememberSaveable { mutableStateOf(form.maxPrice) }
    val reversed = if (form.isReversed) stringResource(Res.string.filters_price_reversed) else null
    PlazaTextField(
        value = min,
        onValueChange = {
            min = it
            onIntent(FeedIntent.MinPriceChanged(it))
        },
        label = stringResource(Res.string.filters_price_from),
        suffix = currencyCode,
        errorText = form.minPriceError?.let { PlazaStrings.amountInputError(it) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
    PlazaTextField(
        value = max,
        onValueChange = {
            max = it
            onIntent(FeedIntent.MaxPriceChanged(it))
        },
        label = stringResource(Res.string.filters_price_to),
        suffix = currencyCode,
        errorText = form.maxPriceError?.let { PlazaStrings.amountInputError(it) } ?: reversed,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
    SectionHeader(stringResource(Res.string.filters_order))
    PlazaChipRow {
        TextChip(stringResource(Res.string.filters_newest), !form.isCheapestFirst) {
            onIntent(FeedIntent.CheapestFirstChanged(false))
        }
        TextChip(stringResource(Res.string.filters_cheapest), form.isCheapestFirst) {
            onIntent(FeedIntent.CheapestFirstChanged(true))
        }
    }
}

@Preview
@Composable
private fun FiltersPreview() {
    PlazaTheme(darkTheme = true) {
        FiltersContent(
            form = FiltersFormUi(
                listOf("UAH", "EUR", "USD"),
                currencyCode = "UAH",
                minPrice = "300",
                maxPrice = "200",
                isReversed = true,
            ),
            onIntent = {},
            onApply = {},
            onCancel = {},
            onClear = {},
        )
    }
}
