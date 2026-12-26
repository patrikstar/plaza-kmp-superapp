package io.github.patrikstar.plaza.core.paging

import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The pages of a Paging 3 flow as one plain list: what `collectAsLazyPagingItems()` is for Compose, for SwiftUI.
 *
 * The UI collects [state], runs [keepLoading] while the list is on screen and tells [onShown] which row came up: that is what
 * loads the next page. Main thread only.
 */
public class PagedItems<T : Any>(private val pages: Flow<PagingData<T>>) {

    private val _state = MutableStateFlow(PagedItemsState<T>(items = emptyList(), status = PagedItemsStatus.Loading))
    public val state: StateFlow<PagedItemsState<T>> = _state.asStateFlow()

    private val presenter = object : PagingDataPresenter<T>() {
        override suspend fun presentPagingDataEvent(event: PagingDataEvent<T>) = publish()
    }

    /** Runs until it is cancelled. Collected again, it starts with the pages the ViewModel has cached. */
    public suspend fun keepLoading() {
        withContext(Dispatchers.Main) {
            launch { presenter.loadStateFlow.collect { publish() } }
            pages.collectLatest { presenter.collectFrom(it) }
        }
    }

    /** [index] in [PagedItemsState.items]. */
    public fun onShown(index: Int) {
        // The UI may still draw a list that has just become shorter.
        if (index in 0 until presenter.size) presenter[index]
    }

    /** Loads again what failed: the first page or the next one. */
    public fun retry() {
        presenter.retry()
    }

    /** Loads everything again from the first page, and returns when it is there or has failed. Needs [keepLoading] running. */
    public suspend fun refresh() {
        withContext(Dispatchers.Main) {
            val finished = CompletableDeferred<Unit>()
            var hasStarted = false
            // Not `loadStateFlow`: a quick load could start and end between two of its values.
            val listener = { states: CombinedLoadStates ->
                if (states.refresh is LoadState.Loading) {
                    hasStarted = true
                } else if (hasStarted) {
                    finished.complete(Unit)
                }
            }
            presenter.addLoadStateListener(listener)
            try {
                presenter.refresh()
                withTimeoutOrNull(MAX_REFRESH) { finished.await() }
            } finally {
                presenter.removeLoadStateListener(listener)
            }
        }
    }

    private fun publish() {
        val items = presenter.snapshot().items
        _state.value = PagedItemsState(items, statusOf(presenter.loadStateFlow.value, hasItems = items.isNotEmpty()))
    }

    private companion object {
        /** The list goes on loading; only the spinner of "pull to refresh" must not turn for ever. */
        val MAX_REFRESH: Duration = 30.seconds
    }
}

public data class PagedItemsState<T : Any>(val items: List<T>, val status: PagedItemsStatus)

public enum class PagedItemsStatus {
    /** The first page is on its way and there is nothing to show yet. */
    Loading,

    /** The first page didn't load. */
    Failed,

    /** Loaded, and there is nothing. */
    Empty,

    /** Nothing is going on: there may be more pages. */
    Idle,
    LoadingMore,

    /** The next page didn't load; the ones before it stay. */
    MoreFailed,
}

private fun statusOf(states: CombinedLoadStates?, hasItems: Boolean): PagedItemsStatus {
    if (states == null) return PagedItemsStatus.Loading
    return when (states.refresh) {
        is LoadState.Error -> PagedItemsStatus.Failed
        is LoadState.Loading -> if (hasItems) PagedItemsStatus.Idle else PagedItemsStatus.Loading
        is LoadState.NotLoading -> when (val append = states.append) {
            is LoadState.Loading -> PagedItemsStatus.LoadingMore
            is LoadState.Error -> PagedItemsStatus.MoreFailed
            is LoadState.NotLoading -> when {
                hasItems -> PagedItemsStatus.Idle
                append.endOfPaginationReached -> PagedItemsStatus.Empty
                else -> PagedItemsStatus.Loading
            }
        }
    }
}
