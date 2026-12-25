package io.github.patrikstar.plaza.feature.marketplace.presentation.feed

import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPage
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.toItem

/** One [query] of the feed. @property number another one for each. */
internal data class FeedSearch(val number: Int, val query: ListingQuery)

/**
 * Paging 3 over the server's keyset pages (ADR-029, ADR-050): the key is the cursor where the previous page ended, `null`
 * for the first. Pages only go forward, so a reload starts from the top.
 *
 * @param onPage called with every page before it shows.
 */
internal class ListingsPagingSource(
    private val repository: MarketplaceRepository,
    private val search: FeedSearch,
    private val moneyFormatter: MoneyFormatter,
    private val onPage: (ListingPage) -> Unit,
) : PagingSource<String, FeedItem>() {

    /** A listing whose price is changed meanwhile may come again on a later page, and a list can't show a key twice. */
    private val loadedIds = mutableSetOf<String>()

    override suspend fun load(params: LoadParams<String>): LoadResult<String, FeedItem> =
        when (val page = repository.page(search.query, params.key, params.loadSize)) {
            is Outcome.Success -> {
                onPage(page.value)
                LoadResult.Page(
                    data = page.value.listings
                        .filter { loadedIds.add(it.id.value) }
                        .map { FeedItem("${search.number}/${it.id.value}", it.toItem(moneyFormatter)) },
                    prevKey = null,
                    nextKey = page.value.next,
                )
            }
            is Outcome.Failure -> LoadResult.Error(AppErrorException(page.error))
        }

    override fun getRefreshKey(state: PagingState<String, FeedItem>): String? = null
}
