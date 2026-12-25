package io.github.patrikstar.plaza.feature.marketplace.presentation

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.feed.FeedViewModel
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class FeedViewModelTest : MainDispatcherTest() {

    private val repository = FakeMarketplaceRepository()
    private val navigator = Navigator(Home).apply { navigate(MarketplaceRoute.Feed) }

    private fun viewModel() = FeedViewModel(repository, FakeMoneyFormatter, navigator)

    private suspend fun FeedViewModel.titles() = listings.asSnapshot().map { it.listing.title }

    @Test
    fun loadsPageAfterPage() = runTest {
        repository.onSale = List(45) { summary("listing-$it") }
        val listings = viewModel().listings.asSnapshot { scrollTo(44) }

        assertEquals(repository.onSale.map { it.title }, listings.map { it.listing.title })
        assertEquals("UAH 10000", listings.first().listing.price)
    }

    /** It can come twice when its price changes between two pages, and a list can't have the same key twice. */
    @Test
    fun aListingShowsOnce() = runTest {
        repository.onSale = List(20) { summary("listing-$it") } + summary("listing-3") + summary("last")
        val keys = viewModel().listings.asSnapshot { scrollTo(20) }.map { it.key }

        assertEquals(21, keys.size)
        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun saysWhenTheListingsAreSavedOnes() = runTest {
        repository.onSale = listOf(summary("a"))
        repository.isOffline = true
        val viewModel = viewModel()
        viewModel.titles()
        assertTrue(viewModel.state.value.isSaved)

        repository.isOffline = false
        repository.change()
        viewModel.titles()
        assertFalse(viewModel.state.value.isSaved)
    }

    @Test
    fun searchesAfterAPauseInTyping() = runTest {
        val viewModel = viewModel()
        viewModel.titles()
        viewModel.onIntent(FeedIntent.SearchClicked)
        for (text in listOf("b", "bi", "bike ")) viewModel.onIntent(FeedIntent.SearchTextChanged(text))
        testScheduler.advanceTimeBy(FeedViewModel.SEARCH_DELAY)
        testScheduler.runCurrent()
        viewModel.titles()

        assertEquals(listOf("", "bike"), repository.queries.map { it.text }.distinct())
        assertTrue(viewModel.state.value.isNarrowed)

        viewModel.onIntent(FeedIntent.BackClicked)
        assertFalse(viewModel.state.value.isSearching || viewModel.state.value.isNarrowed)
        assertEquals(MarketplaceRoute.Feed, navigator.current)
        viewModel.onIntent(FeedIntent.BackClicked)
        assertEquals(Home, navigator.current)
    }

    @Test
    fun everySearchHasKeysOfItsOwn() = runTest {
        repository.onSale = listOf(summary("a"))
        val viewModel = viewModel()
        val before = viewModel.listings.asSnapshot().single().key
        viewModel.onIntent(FeedIntent.CategorySelected(CategoryUi.Sport))
        val after = viewModel.listings.asSnapshot().single().key

        assertNotEquals(before, after)
        assertEquals(1, viewModel.state.value.searchNumber)
        assertEquals(ListingCategory.Sport, repository.queries.last().category)
        // The same chip again isn't another search.
        viewModel.onIntent(FeedIntent.CategorySelected(CategoryUi.Sport))
        assertEquals(1, viewModel.state.value.searchNumber)
    }

    @Test
    fun filtersApplyTogether() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(FeedIntent.FiltersClicked)
        viewModel.onIntent(FeedIntent.ConditionSelected(ConditionUi.New))
        viewModel.onIntent(FeedIntent.CurrencySelected("EUR"))
        viewModel.onIntent(FeedIntent.MinPriceChanged("200"))
        viewModel.onIntent(FeedIntent.MaxPriceChanged("100"))
        assertTrue(viewModel.state.value.filtersForm!!.isReversed)
        viewModel.onIntent(FeedIntent.FiltersApplied)
        assertEquals(0, viewModel.state.value.activeFilters, "Not while the range is wrong")

        viewModel.onIntent(FeedIntent.MaxPriceChanged("300.5"))
        viewModel.onIntent(FeedIntent.CheapestFirstChanged(true))
        viewModel.onIntent(FeedIntent.FiltersApplied)
        viewModel.titles()

        val query = repository.queries.last()
        assertEquals(ListingCondition.New to Currency.EUR, query.condition to query.currency)
        assertEquals(200_00L to 300_50L, query.minPrice?.amountMinor to query.maxPrice?.amountMinor)
        assertTrue(query.isCheapestFirst)
        assertEquals(4, viewModel.state.value.activeFilters)

        viewModel.onIntent(FeedIntent.FiltersClicked)
        assertEquals("300.50", viewModel.state.value.filtersForm!!.maxPrice)
        viewModel.onIntent(FeedIntent.FiltersCleared)
        viewModel.titles()
        assertNull(viewModel.state.value.filtersForm)
        assertEquals(ListingQuery.Everything, repository.queries.last())
    }

    /** What was typed for another currency must not be sent, or stop the sheet from closing. */
    @Test
    fun pricesMeanNothingWithoutACurrency() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(FeedIntent.FiltersClicked)
        viewModel.onIntent(FeedIntent.CurrencySelected("UAH"))
        viewModel.onIntent(FeedIntent.MinPriceChanged("abc"))
        viewModel.onIntent(FeedIntent.CheapestFirstChanged(true))
        assertEquals(AmountInputError.InvalidFormat, viewModel.state.value.filtersForm!!.minPriceError)

        viewModel.onIntent(FeedIntent.CurrencySelected(null))
        assertTrue(viewModel.state.value.filtersForm!!.canApply)
        viewModel.onIntent(FeedIntent.FiltersApplied)
        viewModel.titles()
        assertEquals(ListingQuery.Everything, repository.queries.last())
    }
}
