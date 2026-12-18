package io.github.patrikstar.plaza.feature.split.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.amount_error_fraction
import io.github.patrikstar.plaza.feature.split.ui.resources.amount_error_invalid
import io.github.patrikstar.plaza.feature.split.ui.resources.amount_error_not_positive
import io.github.patrikstar.plaza.feature.split.ui.resources.amount_error_required
import io.github.patrikstar.plaza.feature.split.ui.resources.amount_error_too_large
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun amountErrorText(error: AmountInputError): String = when (error) {
    AmountInputError.Required -> stringResource(Res.string.amount_error_required)
    AmountInputError.InvalidFormat -> stringResource(Res.string.amount_error_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.amount_error_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.amount_error_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.amount_error_too_large)
}
