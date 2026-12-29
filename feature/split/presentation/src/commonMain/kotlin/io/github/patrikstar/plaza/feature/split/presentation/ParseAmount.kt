package io.github.patrikstar.plaza.feature.split.presentation

import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.feature.split.domain.ExpenseLimits
import io.github.patrikstar.plaza.shared.kernel.Currency

/** Of an expense or a settlement: not more than the server accepts. */
internal fun parseAmount(input: String, currency: Currency): AmountParseResult =
    AmountParser.parse(input, currency, maxMinor = ExpenseLimits.MAX_AMOUNT_MINOR)
