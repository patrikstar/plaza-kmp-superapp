package io.github.patrikstar.plaza.feature.tickets.domain

import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * A card that can pay for tickets in its account's currency.
 *
 * @property number masked.
 * @property name what I call it; `null` for a card without a name.
 */
public data class PayingCard(val id: String, val number: String, val name: String?)

/** The cards of my open account in a currency, without frozen ones. Fails as the accounts do. */
public class ObservePayingCards(private val accounts: AccountsSource) {
    public operator fun invoke(currency: Currency): Flow<List<PayingCard>> =
        combine(accounts.observeAccounts(), accounts.observeCards()) { open, cards ->
            val accountIds = open.filter { it.currency == currency }.map { it.id }
            cards.filter { it.accountId in accountIds && !it.isFrozen }
                .map { PayingCard(it.id.value, it.number.masked, it.name) }
        }
}
