package io.github.patrikstar.plaza.feature.marketplace.presentation.feed

import androidx.lifecycle.viewModelScope
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.AmountParseResult
import io.github.patrikstar.plaza.core.presentation.format.AmountParser
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.toDomain
import io.github.patrikstar.plaza.feature.marketplace.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Everything for sale (ADR-050). The search, the category and the filters all narrow the same paged list: typed text
 * waits for a pause ([SEARCH_DELAY]), everything else applies at once and starts from the first listing.
 */
public class FeedViewModel internal constructor(
    private val repository: MarketplaceRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<FeedUiState, FeedIntent, FeedEffect>(FeedUiState()) {

    /** What the pages are loaded with. A StateFlow because Paging reads it from its own coroutines (ADR-024). */
    private val search = MutableStateFlow(FeedSearch(number = 0, ListingQuery.Everything))
    private var searchJob: Job? = null

    private val pagingSources = InvalidatingPagingSourceFactory {
        ListingsPagingSource(repository, search.value, moneyFormatter, onPage = { page ->
            reduce { copy(isSaved = page.isSaved) }
        })
    }

    /** Collect once per screen; survives configuration changes (cached in the ViewModel's scope). */
    public val listings: Flow<PagingData<FeedItem>> =
        Pager(
            // The first page is as long as the others: the saved feed is a whole number of them.
            PagingConfig(pageSize = PAGE_SIZE, initialLoadSize = PAGE_SIZE, enablePlaceholders = false),
            pagingSourceFactory = pagingSources,
        )
            .flow
            .cachedIn(viewModelScope)

    init {
        repository.observeChanges().onEach { pagingSources.invalidate() }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: FeedIntent) {
        when (intent) {
            FeedIntent.SearchClicked -> reduce { copy(isSearching = true) }
            is FeedIntent.SearchTextChanged -> searchFor(intent.text)
            is FeedIntent.CategorySelected -> {
                reduce { copy(category = intent.category) }
                applyQuery { copy(category = intent.category?.toDomain()) }
            }
            FeedIntent.FiltersClicked -> openFilters()
            is FeedIntent.ConditionSelected -> updateFilters { copy(condition = intent.condition) }
            is FeedIntent.CurrencySelected -> updateFilters { copy(currencyCode = intent.currencyCode) }
            is FeedIntent.MinPriceChanged -> updateFilters { copy(minPrice = intent.text) }
            is FeedIntent.MaxPriceChanged -> updateFilters { copy(maxPrice = intent.text) }
            is FeedIntent.CheapestFirstChanged -> updateFilters { copy(isCheapestFirst = intent.isOn) }
            FeedIntent.FiltersApplied -> applyFilters()
            FeedIntent.FiltersCleared -> {
                reduce { copy(filtersForm = null) }
                applyQuery { ListingQuery(text = text, category = category) }
            }
            FeedIntent.FiltersDismissed -> reduce { copy(filtersForm = null) }
            is FeedIntent.ListingClicked -> navigator.navigate(MarketplaceRoute.Listing(intent.listingId))
            FeedIntent.SellClicked -> navigator.navigate(MarketplaceRoute.Form())
            FeedIntent.MyListingsClicked -> navigator.navigate(MarketplaceRoute.MyListings)
            FeedIntent.OrdersClicked -> navigator.navigate(MarketplaceRoute.Orders)
            FeedIntent.BackClicked -> if (currentState.isSearching) closeSearch() else navigator.back()
        }
    }

    private fun searchFor(text: String) {
        reduce { copy(searchText = text) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DELAY)
            applyQuery { copy(text = text.trim()) }
        }
    }

    private fun closeSearch() {
        searchJob?.cancel()
        reduce { copy(isSearching = false, searchText = "") }
        applyQuery { copy(text = "") }
    }

    /** Opens with the filters in use, so they can be corrected. */
    private fun openFilters() {
        val current = search.value.query
        reduce {
            copy(
                filtersForm = FiltersFormUi(
                    currencies = ListingRules.currencies.map { it.code },
                    condition = current.condition?.toUi(),
                    currencyCode = current.currency?.code,
                    minPrice = current.minPrice?.let(AmountParser::toInput).orEmpty(),
                    maxPrice = current.maxPrice?.let(AmountParser::toInput).orEmpty(),
                    isCheapestFirst = current.isCheapestFirst,
                ),
            )
        }
    }

    private fun updateFilters(change: FiltersFormUi.() -> FiltersFormUi) {
        val form = currentState.filtersForm?.change() ?: return
        val prices = form.prices()
        reduce {
            copy(
                filtersForm = form.copy(
                    minPriceError = prices?.min?.error,
                    maxPriceError = prices?.max?.error,
                    isReversed = prices != null && prices.min.money != null && prices.max.money != null &&
                        prices.min.money > prices.max.money,
                ),
            )
        }
    }

    private fun applyFilters() {
        val form = currentState.filtersForm?.takeIf { it.canApply } ?: return
        val prices = form.prices()
        reduce { copy(filtersForm = null) }
        applyQuery {
            ListingQuery(
                text = text,
                category = category,
                condition = form.condition?.toDomain(),
                currency = prices?.currency,
                minPrice = prices?.min?.money,
                maxPrice = prices?.max?.money,
                isCheapestFirst = prices != null && form.isCheapestFirst,
            )
        }
    }

    /** Reloads the list only when the query really changed: selecting the same chip again keeps it in place. */
    private fun applyQuery(change: ListingQuery.() -> ListingQuery) {
        val changed = search.value.query.change()
        if (changed == search.value.query) return
        search.update { FeedSearch(it.number + 1, changed) }
        reduce {
            copy(
                searchNumber = search.value.number,
                activeFilters = changed.countFilters(),
                isNarrowed = changed.isNarrowed(),
                isSaved = false,
            )
        }
        pagingSources.invalidate()
    }

    internal companion object {
        const val PAGE_SIZE: Int = 20

        /** Long enough to skip the letters in between, short enough to feel immediate. */
        val SEARCH_DELAY: Duration = 300.milliseconds
    }
}

private fun ListingQuery.countFilters(): Int =
    listOf(condition != null, currency != null, minPrice != null || maxPrice != null, isCheapestFirst).count { it }

private fun ListingQuery.isNarrowed(): Boolean = copy(isCheapestFirst = false) != ListingQuery.Everything

private class PriceRange(val currency: Currency, val min: PriceBound, val max: PriceBound)

/** One end of the range: at most one of the two is set; neither when the field is empty (an open end). */
private class PriceBound(val money: Money? = null, val error: AmountInputError? = null)

/** `null` without a currency: then there are no prices to compare. */
private fun FiltersFormUi.prices(): PriceRange? {
    val currency = ListingRules.currencies.firstOrNull { it.code == currencyCode } ?: return null
    return PriceRange(currency, parseBound(minPrice, currency), parseBound(maxPrice, currency))
}

private fun parseBound(text: String, currency: Currency): PriceBound =
    when (val parsed = AmountParser.parse(text, currency)) {
        is AmountParseResult.Valid -> PriceBound(money = parsed.money)
        is AmountParseResult.Invalid -> PriceBound(error = parsed.error.takeIf { it != AmountInputError.Required })
    }
