package io.github.patrikstar.plaza.feature.banking.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountRulesTest {

    @Test
    fun eurosComeFirstThenDollarsThenHryvniasThenTheRest() {
        val accounts = listOf(Currency("PLN", 2), Currency.UAH, Currency.USD, Currency("GBP", 2), Currency.EUR)
            .map { BankAccount(AccountId(it.code), it.code, "UA1", Money(0, it)) }

        assertEquals(
            listOf("EUR", "USD", "UAH", "PLN", "GBP"),
            AccountRules.inDisplayOrder(accounts).map { it.currency.code },
        )
    }
}
