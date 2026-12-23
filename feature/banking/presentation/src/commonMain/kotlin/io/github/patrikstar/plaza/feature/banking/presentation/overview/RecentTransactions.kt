package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.CardId
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** The newest transactions of every account and of every card, newest first. */
internal class RecentTransactions(
    val byAccount: Map<AccountId, List<BankTransaction>>,
    val byCard: Map<CardId, List<BankTransaction>>,
)

/**
 * The newest [limit] transactions of each account and each card; follows every change. All of them at once, so swiping
 * from one to the next never waits. Where a history can't be read there are none: its own screen says what is wrong.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun BankingRepository.observeRecentTransactions(limit: Int): Flow<RecentTransactions> {
    // Freezing a card changes the card, not its payments.
    val cardOwners = observeCards().map { cards -> cards.map { it.id to it.accountId } }.distinctUntilChanged()
    return combine(observeAccounts(), cardOwners, ::Pair).flatMapLatest { (accounts, cards) ->
        if (accounts.isEmpty()) return@flatMapLatest flowOf(RecentTransactions(emptyMap(), emptyMap()))
        val perAccount = accounts.map { account ->
            val ownCards = cards.filter { (_, accountId) -> accountId == account.id }.map { (cardId, _) -> cardId }
            observeHistoryChanges(account.id)
                .onStart { emit(Unit) }
                .map {
                    RecentTransactions(
                        byAccount = mapOf(account.id to newest(account.id, TransactionQuery(), limit)),
                        byCard = ownCards.associateWith { newest(account.id, TransactionQuery(cardId = it), limit) },
                    )
                }
        }
        combine(perAccount) { parts ->
            RecentTransactions(
                byAccount = parts.fold(emptyMap()) { all, part -> all + part.byAccount },
                byCard = parts.fold(emptyMap()) { all, part -> all + part.byCard },
            )
        }
    }
}

private suspend fun BankingRepository.newest(
    accountId: AccountId,
    query: TransactionQuery,
    limit: Int,
): List<BankTransaction> = when (val page = transactionsPage(accountId, query, after = null, limit = limit)) {
    is Outcome.Success -> page.value.transactions
    is Outcome.Failure -> emptyList()
}
