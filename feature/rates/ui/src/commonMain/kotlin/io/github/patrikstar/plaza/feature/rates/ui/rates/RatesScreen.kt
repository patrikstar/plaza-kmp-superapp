package io.github.patrikstar.plaza.feature.rates.ui.rates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RateRow
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RatesIntent
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RatesUiState
import io.github.patrikstar.plaza.feature.rates.presentation.rates.RatesViewModel
import io.github.patrikstar.plaza.feature.rates.ui.resources.Res
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_amount_error_fraction
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_amount_error_invalid
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_amount_error_not_positive
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_amount_error_too_large
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_amount_label
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_base_action
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_converted_a11y
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_loading
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_rate
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_source
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_stale
import io.github.patrikstar.plaza.feature.rates.ui.resources.rates_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun RatesRoute(
    modifier: Modifier = Modifier,
    viewModel: RatesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    RatesScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RatesScreen(
    state: RatesUiState,
    onIntent: (RatesIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.rates_title),
        modifier = modifier,
        onBack = { onIntent(RatesIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.rates_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            return@PlazaScreenScaffold
        }
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onIntent(RatesIntent.RefreshPulled) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                item(key = "amount") { AmountInput(state, onIntent) }
                if (state.isStale) {
                    item(key = "stale") {
                        Note(stringResource(Res.string.rates_stale), PlazaTheme.colors.statusWarning)
                    }
                }
                items(state.rows, key = { it.code }) { row -> RateRowItem(state.baseCode, row) }
                item(key = "source") { Note(stringResource(Res.string.rates_source), PlazaTheme.colors.textSecondary) }
            }
        }
    }
}

/** Local text state: the field must not jump while the ViewModel re-parses (same as the expense form). */
@Composable
private fun AmountInput(state: RatesUiState, onIntent: (RatesIntent) -> Unit) {
    var amount by rememberSaveable { mutableStateOf(state.amountInput) }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        modifier = Modifier.padding(bottom = PlazaSpacing.xs),
    ) {
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(RatesIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.rates_amount_label),
            modifier = Modifier.weight(1f),
            errorText = state.amountError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        val baseAction = stringResource(Res.string.rates_base_action, state.baseCode)
        PlazaButton(
            text = state.baseCode,
            onClick = { onIntent(RatesIntent.BaseClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.padding(top = PlazaSpacing.xs).semantics { contentDescription = baseAction },
        )
    }
}

@Composable
private fun RateRowItem(baseCode: String, row: RateRow) {
    PlazaListRow(title = row.code, subtitle = stringResource(Res.string.rates_rate, baseCode, row.rate, row.code)) {
        row.converted?.let { converted ->
            AmountText(
                formattedAmount = converted,
                direction = AmountDirection.Neutral,
                accessibilityLabel = stringResource(Res.string.rates_converted_a11y, row.code, converted),
            )
        }
    }
}

@Composable
private fun Note(text: String, color: Color) {
    Text(
        text = text,
        style = PlazaTheme.typography.caption,
        color = color,
        modifier = Modifier.padding(vertical = PlazaSpacing.xs),
    )
}

@Composable
private fun amountErrorText(error: AmountInputError): String = when (error) {
    // Not shown: an empty field just hides the results (RatesViewModel).
    AmountInputError.Required -> ""
    AmountInputError.InvalidFormat -> stringResource(Res.string.rates_amount_error_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.rates_amount_error_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.rates_amount_error_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.rates_amount_error_too_large)
}

private val previewState = RatesUiState(
    isLoading = false,
    baseCode = "EUR",
    rows = listOf(
        RateRow("USD", "1.071", "$107.10"),
        RateRow("UAH", "48.498", "₴4,849.80"),
        RateRow("JPY", "163.12", "¥16,312"),
    ),
)

@Preview
@Composable
private fun RatesContentDarkPreview() {
    PlazaTheme(darkTheme = true) { RatesScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun RatesStaleLightPreview() {
    PlazaTheme(darkTheme = false) { RatesScreen(state = previewState.copy(isStale = true), onIntent = {}) }
}

@Preview
@Composable
private fun RatesInvalidAmountPreview() {
    PlazaTheme(darkTheme = false) {
        RatesScreen(
            state = previewState.copy(
                amountInput = "12abc",
                amountError = AmountInputError.InvalidFormat,
                rows = previewState.rows.map { it.copy(converted = null) },
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun RatesLoadingPreview() {
    PlazaTheme(darkTheme = true) { RatesScreen(state = RatesUiState(isLoading = true), onIntent = {}) }
}
