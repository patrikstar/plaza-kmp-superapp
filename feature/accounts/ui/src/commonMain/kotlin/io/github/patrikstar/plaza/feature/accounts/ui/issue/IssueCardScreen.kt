package io.github.patrikstar.plaza.feature.accounts.ui.issue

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.CardAccountUi
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.IssueCardIntent
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.IssueCardUiState
import io.github.patrikstar.plaza.feature.accounts.presentation.issue.IssueCardViewModel
import io.github.patrikstar.plaza.feature.accounts.ui.networkName
import io.github.patrikstar.plaza.feature.accounts.ui.resources.Res
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_account
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_confirm
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_name
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_name_too_long
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_network
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_note
import io.github.patrikstar.plaza.feature.accounts.ui.resources.issue_card_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Rendered inside the shell's bottom sheet (ADR-018), so it draws only the sheet's content: no scaffold. */
@Composable
public fun IssueCardRoute(
    modifier: Modifier = Modifier,
    viewModel: IssueCardViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    IssueCardScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun IssueCardScreen(
    state: IssueCardUiState,
    onIntent: (IssueCardIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Local, as in the other forms: a field whose value lags behind the keyboard drops characters.
    var name by rememberSaveable { mutableStateOf(state.name) }
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.issue_card_title),
            onCancel = { onIntent(IssueCardIntent.CloseClicked) },
            confirmText = stringResource(Res.string.issue_card_confirm),
            onConfirm = { onIntent(IssueCardIntent.IssueClicked) },
            confirmEnabled = state.canIssue,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PlazaSpacing.md)
                .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            SectionHeader(stringResource(Res.string.issue_card_account))
            PlazaChipRow {
                state.accounts.forEach { account ->
                    PlazaFilterChip(
                        selected = account.id == state.accountId,
                        onClick = { onIntent(IssueCardIntent.AccountSelected(account.id)) },
                        label = { Text("${account.name} · ${account.currencyCode}") },
                    )
                }
            }
            SectionHeader(stringResource(Res.string.issue_card_network))
            PlazaChipRow {
                state.networks.forEach { key ->
                    PlazaFilterChip(
                        selected = key == state.networkKey,
                        onClick = { onIntent(IssueCardIntent.NetworkSelected(key)) },
                        label = { Text(networkName(key)) },
                    )
                }
            }
            PlazaTextField(
                value = name,
                onValueChange = {
                    name = it
                    onIntent(IssueCardIntent.NameChanged(it))
                },
                label = stringResource(Res.string.issue_card_name),
                errorText = if (state.isNameTooLong) {
                    stringResource(Res.string.issue_card_name_too_long, state.maxNameLength)
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            Text(
                text = stringResource(Res.string.issue_card_note),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

private val previewState = IssueCardUiState(
    accounts = listOf(
        CardAccountUi("a", "Currency account", "EUR"),
        CardAccountUi("b", "Regular account", "UAH"),
    ),
    accountId = "a",
    name = "Online",
)

@Preview
@Composable
private fun IssueCardDarkPreview() {
    PlazaTheme(darkTheme = true) { IssueCardScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun IssueCardNameTooLongLightPreview() {
    PlazaTheme(darkTheme = false) {
        IssueCardScreen(state = previewState.copy(isNameTooLong = true), onIntent = {})
    }
}
