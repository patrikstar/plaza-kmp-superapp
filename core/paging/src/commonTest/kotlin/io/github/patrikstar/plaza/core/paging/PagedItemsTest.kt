package io.github.patrikstar.plaza.core.paging

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class PagedItemsTest : MainDispatcherTest() {

    private val numbers = Numbers(count = 25)

    // The presenter takes `Dispatchers.Main` when it is created, and on iOS that is the real one until the test has replaced it.
    private val items by lazy {
        PagedItems(
            Pager(PagingConfig(pageSize = 10, initialLoadSize = 10, prefetchDistance = 2, enablePlaceholders = false)) {
                NumbersSource(numbers)
            }.flow,
        )
    }

    private fun observing(block: suspend () -> Unit) = runTest {
        val observing = launch(UnconfinedTestDispatcher(testScheduler)) { items.keepLoading() }
        block()
        observing.cancel()
    }

    @Test
    fun loadsTheNextPageWhenARowNearTheEndIsShown() = observing {
        assertEquals((0..9).toList(), items.state.value.items)
        assertEquals(PagedItemsStatus.Idle, items.state.value.status)

        items.onShown(3)
        assertEquals(10, items.state.value.items.size)

        items.onShown(9)
        assertEquals((0..19).toList(), items.state.value.items)
    }

    @Test
    fun keepsThePagesWhenTheNextOneFails() = observing {
        numbers.fails = true
        items.onShown(9)
        assertEquals(PagedItemsState((0..9).toList(), PagedItemsStatus.MoreFailed), items.state.value)

        numbers.fails = false
        items.retry()
        assertEquals(20, items.state.value.items.size)
    }

    @Test
    fun saysWhenTheFirstPageFails() {
        numbers.fails = true
        observing {
            assertEquals(PagedItemsState(emptyList<Int>(), PagedItemsStatus.Failed), items.state.value)

            numbers.fails = false
            items.retry()
            assertEquals(PagedItemsStatus.Idle, items.state.value.status)
        }
    }

    @Test
    fun saysWhenThereIsNothing() {
        numbers.count = 0
        observing { assertEquals(PagedItemsState(emptyList<Int>(), PagedItemsStatus.Empty), items.state.value) }
    }

    @Test
    fun refreshReturnsWhenTheFirstPageIsThereAgain() = observing {
        numbers.count = 5
        items.refresh()
        assertEquals((0..4).toList(), items.state.value.items)
    }

    @Test
    fun refreshReturnsWhenItFails() = observing {
        numbers.fails = true
        items.refresh()
        assertEquals(PagedItemsStatus.Failed, items.state.value.status)
    }

    @Test
    fun ignoresARowThatIsGone() = observing {
        items.onShown(99)
        assertEquals(10, items.state.value.items.size)
    }
}

private class Numbers(var count: Int, var fails: Boolean = false)

private class NumbersSource(private val numbers: Numbers) : PagingSource<Int, Int>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Int> {
        if (numbers.fails) return LoadResult.Error(IllegalStateException("No connection"))
        val from = params.key ?: 0
        val to = minOf(from + params.loadSize, numbers.count)
        return LoadResult.Page((from until to).toList(), prevKey = null, nextKey = to.takeIf { it < numbers.count })
    }

    override fun getRefreshKey(state: PagingState<Int, Int>): Int? = null
}
