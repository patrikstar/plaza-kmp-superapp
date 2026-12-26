package io.github.patrikstar.plaza.feature.subscriptions.domain

import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * A card that can pay for a subscription in its [currency].
 *
 * @property number masked.
 * @property name what I call it; `null` for a card without a name.
 */
public data class PayingCard(val id: String, val number: String, val name: String?, val currency: Currency)

/** The cards of my open accounts, also frozen ones. Fails as the accounts do. */
public class ObservePayingCards(private val accounts: AccountsSource) {
    public operator fun invoke(): Flow<List<PayingCard>> =
        combine(accounts.observeAccounts(), accounts.observeCards()) { open, cards ->
            val currencies = open.associate { it.id to it.currency }
            cards.mapNotNull { card ->
                currencies[card.accountId]?.let { PayingCard(card.id.value, card.number.masked, card.name, it) }
            }
        }
}
