package io.github.patrikstar.plaza.feature.accounts.presentation.history

import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankTransaction
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery

/**
 * Paging 3 over the accounts' keyset pages (ADR-029): the key is the cursor where the previous page ended, `null`
 * for the newest. Pages only go forward (newer transactions come by reloading from the top), so a reload starts
 * again from the newest.
 */
internal class TransactionsPagingSource(
    private val accounts: AccountsSource,
    private val accountId: AccountId,
    private val query: TransactionQuery,
) : PagingSource<TransactionCursor, BankTransaction>() {

    override suspend fun load(params: LoadParams<TransactionCursor>): LoadResult<TransactionCursor, BankTransaction> =
        when (val page = accounts.transactionsPage(accountId, query, params.key, params.loadSize)) {
            is Outcome.Success -> LoadResult.Page(
                data = page.value.transactions,
                prevKey = null,
                nextKey = page.value.next,
            )
            is Outcome.Failure -> LoadResult.Error(AppErrorException(page.error))
        }

    override fun getRefreshKey(state: PagingState<TransactionCursor, BankTransaction>): TransactionCursor? = null
}
