package io.github.patrikstar.plaza.core.testing

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.math.abs

/** Stable output for assertions ("UAH 12345"): real locale data differs between JVM and iOS versions. */
public object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String = "${money.currency.code} ${abs(money.amountMinor)}"
}
