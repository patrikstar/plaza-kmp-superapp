package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.feature.chat.database.MoneyColumns
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCard
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardKind
import io.github.patrikstar.plaza.feature.chat.domain.MoneyCardStatus
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

internal fun MoneyColumns.amount(): Money = Money(amountMinor, Currency(currencyCode, currencyFractionDigits))

/** An unknown key (written by a newer version) fails the read loudly, like an unknown message status. */
internal fun MoneyColumns.toDomain(): MoneyCard = MoneyCard(
    kind = checkNotNull(MoneyCardKind.byKey(kind)) { "Money card kind '$kind'" },
    amount = amount(),
    status = checkNotNull(MoneyCardStatus.byKey(status)) { "Money card status '$status'" },
)

internal fun MoneyCard.toColumns(): MoneyColumns = MoneyColumns(
    kind = kind.key,
    amountMinor = amount.amountMinor,
    currencyCode = amount.currency.code,
    currencyFractionDigits = amount.currency.fractionDigits,
    status = status.key,
)

internal fun openRequest(amount: Money): MoneyCard =
    MoneyCard(MoneyCardKind.Request, amount, MoneyCardStatus.Open)
