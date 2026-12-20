package io.github.patrikstar.plaza.feature.split.ui.settleup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.presentation.details.PersonUi
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpIntent
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpUiState
import io.github.patrikstar.plaza.feature.split.presentation.settleup.SettleUpViewModel
import io.github.patrikstar.plaza.feature.split.ui.amountErrorText
import io.github.patrikstar.plaza.feature.split.ui.paymentText
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.expense_form_cancel
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_amount_label
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_banking_note
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_pay_with_banking
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_pays
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_pays_you
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_save
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_simulated
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_title
import io.github.patrikstar.plaza.feature.split.ui.resources.settle_up_you_pay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018): no scaffold. */
@Composable
public fun SettleUpRoute(
    route: SplitRoute.SettleUp,
    modifier: Modifier = Modifier,
    viewModel: SettleUpViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    SettleUpScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun SettleUpScreen(
    state: SettleUpUiState,
    onIntent: (SettleUpIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.settle_up_title),
            cancelText = stringResource(Res.string.expense_form_cancel),
            onCancel = { onIntent(SettleUpIntent.CloseClicked) },
            confirmText = stringResource(Res.string.settle_up_save),
            onConfirm = { onIntent(SettleUpIntent.SaveClicked) },
            confirmEnabled = state.canSave,
        )
        val from = state.from
        val to = state.to
        if (state.isLoading || from == null || to == null) {
            Box(Modifier.heightIn(min = 160.dp)) {
                LoadingPlaceholder(stringResource(Res.string.settle_up_loading), PaddingValues(PlazaSpacing.md)) {
                    SkeletonCard(SkeletonRowLines)
                }
            }
        } else {
            SettleUpForm(state, from, to, onIntent)
        }
    }
}

/** Local text state: see the expense form for why the field doesn't show `state.amount`. */
@Composable
private fun SettleUpForm(state: SettleUpUiState, from: PersonUi, to: PersonUi, onIntent: (SettleUpIntent) -> Unit) {
    var amount by rememberSaveable { mutableStateOf(state.amount) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        modifier = Modifier
            .padding(horizontal = PlazaSpacing.md)
            .padding(top = PlazaSpacing.xs, bottom = PlazaSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
    ) {
        Text(
            text = paymentText(
                from,
                to,
                betweenOthers = Res.string.settle_up_pays,
                toYou = Res.string.settle_up_pays_you,
                fromYou = Res.string.settle_up_you_pay,
            ),
            style = PlazaTheme.typography.headline,
        )
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(SettleUpIntent.AmountChanged(it))
            },
            label = stringResource(Res.string.settle_up_amount_label),
            modifier = Modifier.focusRequester(focus),
            suffix = state.currencyCode,
            errorText = state.amountError?.let { amountErrorText(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onIntent(SettleUpIntent.SaveClicked) }),
        )
        Text(
            text = stringResource(Res.string.settle_up_simulated),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
        // Only my own debt can be paid from my bank account (ADR-030).
        if (from == PersonUi.You) {
            Text(
                text = stringResource(Res.string.settle_up_banking_note),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
            PlazaButton(
                text = stringResource(Res.string.settle_up_pay_with_banking),
                onClick = { onIntent(SettleUpIntent.PayThroughBankingClicked) },
                style = PlazaButtonStyle.Secondary,
                enabled = state.canPayThroughBanking,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val previewState = SettleUpUiState(
    isLoading = false,
    from = PersonUi.Member("Andrii"),
    to = PersonUi.You,
    amount = "173.32",
    currencyCode = "UAH",
    canSave = true,
)

@Preview
@Composable
private fun SettleUpPreview() {
    PlazaTheme(darkTheme = true) { SettleUpScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun SettleUpErrorPreview() {
    PlazaTheme(darkTheme = false) {
        SettleUpScreen(
            previewState.copy(amount = "0", amountError = AmountInputError.NotPositive, canSave = false),
            onIntent = {},
        )
    }
}
