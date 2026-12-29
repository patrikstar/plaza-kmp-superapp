package io.github.patrikstar.plaza.feature.accounts.ui.open

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.accounts.api.AccountKind
import io.github.patrikstar.plaza.feature.accounts.presentation.open.OpenAccountIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.open.OpenAccountUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.open.OpenAccountViewModel
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_confirm
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_currency
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_currency_taken
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_name
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_name_too_long
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_account_title
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_savings_currency_taken
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_savings_name
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_savings_terms
import io.github.patrikstar.plaza.feature.accounts.ui.resources.open_savings_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun OpenAccountRoute(
    kind: AccountKind,
    modifier: Modifier = Modifier,
    viewModel: OpenAccountViewModel = koinViewModel(key = kind.key) { parametersOf(kind) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    OpenAccountScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun OpenAccountScreen(
    state: OpenAccountUiState,
    onIntent: (OpenAccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local, as in the other forms: a field whose value lags behind the keyboard drops characters.
    val suggestedName = if (state.isSavings) stringResource(Res.string.open_savings_name) else ""
    var name by rememberSaveable { mutableStateOf(state.name.ifEmpty { suggestedName }) }
    LaunchedEffect(Unit) { if (name != state.name) onIntent(OpenAccountIntent.NameChanged(name)) }
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(
                if (state.isSavings) Res.string.open_savings_title else Res.string.open_account_title,
            ),
            onCancel = { onIntent(OpenAccountIntent.CloseClicked) },
            confirmText = stringResource(Res.string.open_account_confirm),
            onConfirm = { onIntent(OpenAccountIntent.OpenClicked) },
            confirmEnabled = state.canOpen,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PlazaSpacing.md)
                .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            PlazaTextField(
                value = name,
                onValueChange = {
                    name = it
                    onIntent(OpenAccountIntent.NameChanged(it))
                },
                label = stringResource(Res.string.open_account_name),
                errorText = if (state.isNameTooLong) {
                    stringResource(Res.string.open_account_name_too_long, state.maxNameLength)
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            SectionHeader(stringResource(Res.string.open_account_currency))
            PlazaChipRow {
                state.currencies.forEach { code ->
                    PlazaFilterChip(
                        selected = code == state.currencyCode,
                        onClick = { onIntent(OpenAccountIntent.CurrencySelected(code)) },
                        label = { Text(code) },
                    )
                }
            }
            state.rate?.let { rate ->
                Text(
                    text = stringResource(Res.string.open_savings_terms, rate),
                    style = PlazaTheme.typography.body,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
            if (state.isCurrencyTaken) {
                Text(
                    text = stringResource(
                        if (state.isSavings) {
                            Res.string.open_savings_currency_taken
                        } else {
                            Res.string.open_account_currency_taken
                        },
                    ),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = PlazaTheme.typography.body,
                    color = PlazaTheme.colors.amountNegative,
                )
            }
        }
    }
}

private val previewState = OpenAccountUiState(
    name = "Regular account",
    currencies = listOf("UAH", "EUR", "USD"),
    currencyCode = "UAH",
)

@Preview
@Composable
private fun OpenAccountDarkPreview() {
    PlazaTheme(darkTheme = true) { OpenAccountScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun OpenSavingsLightPreview() {
    PlazaTheme(darkTheme = false) {
        OpenAccountScreen(state = previewState.copy(isSavings = true, name = "Savings", rate = "10%"), onIntent = {})
    }
}

@Preview
@Composable
private fun OpenAccountTakenLightPreview() {
    PlazaTheme(darkTheme = false) {
        OpenAccountScreen(state = previewState.copy(isCurrencyTaken = true), onIntent = {})
    }
}
