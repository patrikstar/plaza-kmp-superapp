package io.github.patrikstar.plaza.core.testing

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

public fun uah(minor: Long): Money = Money(minor, Currency.UAH)

public fun eur(minor: Long): Money = Money(minor, Currency.EUR)
