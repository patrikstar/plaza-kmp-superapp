package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.MoneyForm
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_amount
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_note
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_request
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_send
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_title
import org.jetbrains.compose.resources.stringResource

/** How much to send or to ask for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoneySheet(form: MoneyForm, onIntent: (ConversationIntent) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onIntent(ConversationIntent.MoneyFormDismissed) },
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        MoneyFormContent(form, onIntent, Modifier.focusRequester(focus))
    }
}

@Composable
private fun MoneyFormContent(
    form: MoneyForm,
    onIntent: (ConversationIntent) -> Unit,
    amountModifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        modifier = Modifier.fillMaxWidth().padding(horizontal = PlazaSpacing.md).padding(bottom = PlazaSpacing.md),
    ) {
        Text(
            text = stringResource(Res.string.money_title),
            style = PlazaTheme.typography.title,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
            form.currencies.forEach { code ->
                PlazaFilterChip(
                    selected = code == form.currencyCode,
                    onClick = { onIntent(ConversationIntent.MoneyCurrencySelected(code)) },
                    label = { Text(code) },
                )
            }
        }
        // Local, as in the other forms: a field whose value lags behind the keyboard drops characters.
        var amount by rememberSaveable { mutableStateOf(form.amount) }
        PlazaTextField(
            value = amount,
            onValueChange = {
                amount = it
                onIntent(ConversationIntent.MoneyAmountChanged(it))
            },
            label = stringResource(Res.string.money_amount),
            modifier = amountModifier,
            suffix = form.currencyCode,
            errorText = form.error?.let { PlazaStrings.amountInputError(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            PlazaButton(
                text = stringResource(Res.string.money_request),
                onClick = { onIntent(ConversationIntent.RequestMoneyClicked) },
                modifier = Modifier.weight(1f),
                style = PlazaButtonStyle.Secondary,
            )
            PlazaButton(
                text = stringResource(Res.string.money_send),
                onClick = { onIntent(ConversationIntent.SendMoneyClicked) },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = stringResource(Res.string.money_note),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

@Preview
@Composable
private fun MoneySheetPreview() {
    PlazaTheme(darkTheme = true) {
        MoneyFormContent(MoneyForm("350", "UAH", listOf("UAH", "EUR")), onIntent = {})
    }
}
