package io.github.patrikstar.plaza.feature.banking.presentation.history

import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionFilter

/**
 * Paging 3 over the repository's keyset pages (ADR-029): the key is the cursor where the previous page ended, `null`
 * for the newest. Pages only go forward (newer transactions come by reloading from the top), so a reload starts
 * again from the newest.
 */
internal class TransactionsPagingSource(
    private val repository: BankingRepository,
    private val accountId: AccountId,
    private val filter: TransactionFilter,
) : PagingSource<TransactionCursor, BankTransaction>() {

    override suspend fun load(params: LoadParams<TransactionCursor>): LoadResult<TransactionCursor, BankTransaction> =
        when (val page = repository.transactionsPage(accountId, filter, params.key, params.loadSize)) {
            is Outcome.Success -> LoadResult.Page(
                data = page.value.transactions,
                prevKey = null,
                nextKey = page.value.next,
            )
            is Outcome.Failure -> LoadResult.Error(AppErrorException(page.error))
        }

    override fun getRefreshKey(state: PagingState<TransactionCursor, BankTransaction>): TransactionCursor? = null
}
