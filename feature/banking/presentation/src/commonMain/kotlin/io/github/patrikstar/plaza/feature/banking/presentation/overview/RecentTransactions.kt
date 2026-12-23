package io.github.patrikstar.plaza.feature.banking.presentation.overview

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * The newest [limit] transactions over all accounts, newest first; follows every change. An account whose history can't be
 * read is left out: its own screen says what is wrong.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun BankingRepository.observeRecentTransactions(limit: Int): Flow<List<BankTransaction>> =
    observeAccounts().flatMapLatest { accounts ->
        if (accounts.isEmpty()) return@flatMapLatest flowOf(emptyList())
        val newestByAccount = accounts.map { account ->
            observeHistoryChanges(account.id)
                .onStart { emit(Unit) }
                .map {
                    when (val page = transactionsPage(account.id, TransactionQuery(), after = null, limit = limit)) {
                        is Outcome.Success -> page.value.transactions
                        is Outcome.Failure -> emptyList()
                    }
                }
        }
        combine(newestByAccount) { newest ->
            newest.toList().flatten().sortedByDescending { it.occurredAt }.take(limit)
        }
    }
