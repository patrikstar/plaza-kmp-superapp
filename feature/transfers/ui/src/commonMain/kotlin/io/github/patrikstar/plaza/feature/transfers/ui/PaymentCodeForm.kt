package io.github.patrikstar.plaza.feature.transfers.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCodeField
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.transfers.presentation.send.PaymentCodeError
import io.github.patrikstar.plaza.feature.transfers.ui.resources.Res
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_code_emailed
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_code_expired
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_code_invalid
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_code_label
import io.github.patrikstar.plaza.feature.transfers.ui.resources.send_new_code
import org.jetbrains.compose.resources.stringResource

/** The one-time code of a large payment (ADR-030), for a column of the screen or sheet that sends it. */
@Composable
internal fun PaymentCodeForm(
    code: String,
    length: Int,
    error: PaymentCodeError?,
    isSending: Boolean,
    onCodeChange: (String) -> Unit,
    onNewCode: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Text(
        text = stringResource(Res.string.send_code_emailed),
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
    )
    PlazaCodeField(
        value = code,
        length = length,
        onValueChange = onCodeChange,
        accessibilityLabel = stringResource(Res.string.send_code_label),
        modifier = Modifier.focusRequester(focus),
        errorText = error?.let { codeErrorText(it) },
        enabled = !isSending && error != PaymentCodeError.Expired,
    )
    TextButton(onClick = onNewCode, enabled = !isSending) {
        Text(stringResource(Res.string.send_new_code))
    }
}

@Composable
private fun codeErrorText(error: PaymentCodeError): String = stringResource(
    when (error) {
        PaymentCodeError.Invalid -> Res.string.send_code_invalid
        PaymentCodeError.Expired -> Res.string.send_code_expired
    },
)
