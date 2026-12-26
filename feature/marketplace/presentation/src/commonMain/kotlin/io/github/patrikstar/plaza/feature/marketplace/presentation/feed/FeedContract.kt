package io.github.patrikstar.plaza.feature.marketplace.presentation.feed

import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingItem

/**
 * The listings themselves are paged: `FeedViewModel.listings`.
 *
 * @property category `null` for all.
 * @property searchNumber another one for every search, to start its results from the top.
 * @property activeFilters how many of the filters in the sheet are set.
 * @property isNarrowed whether some listings may be missing because of the search or a filter.
 * @property isSaved there was no connection: these listings are from the last visit.
 * @property filtersForm the open sheet; `null` while closed.
 */
public data class FeedUiState(
    val isSearching: Boolean = false,
    val searchText: String = "",
    val category: CategoryUi? = null,
    val searchNumber: Int = 0,
    val activeFilters: Int = 0,
    val isNarrowed: Boolean = false,
    val isSaved: Boolean = false,
    val filtersForm: FiltersFormUi? = null,
)

/** @property key unique in the list, and new for every search, so its results start from the top. */
public data class FeedItem(val key: String, val listing: ListingItem)

/**
 * @property condition `null` for any.
 * @property currencyCode `null` for any; the prices and the order by price need one.
 * @property minPrice as typed; empty for no limit.
 * @property isReversed the lowest price is above the highest.
 */
public data class FiltersFormUi(
    val currencies: List<String>,
    val condition: ConditionUi? = null,
    val currencyCode: String? = null,
    val minPrice: String = "",
    val maxPrice: String = "",
    val minPriceError: AmountInputError? = null,
    val maxPriceError: AmountInputError? = null,
    val isReversed: Boolean = false,
    val isCheapestFirst: Boolean = false,
) {
    val canApply: Boolean get() = minPriceError == null && maxPriceError == null && !isReversed
}

public sealed interface FeedIntent {
    public data object SearchClicked : FeedIntent
    public data class SearchTextChanged(val text: String) : FeedIntent
    public data class CategorySelected(val category: CategoryUi?) : FeedIntent
    public data object FiltersClicked : FeedIntent
    public data class ConditionSelected(val condition: ConditionUi?) : FeedIntent
    public data class CurrencySelected(val currencyCode: String?) : FeedIntent
    public data class MinPriceChanged(val text: String) : FeedIntent
    public data class MaxPriceChanged(val text: String) : FeedIntent
    public data class CheapestFirstChanged(val isOn: Boolean) : FeedIntent
    public data object FiltersApplied : FeedIntent
    public data object FiltersCleared : FeedIntent
    public data object FiltersDismissed : FeedIntent
    public data class ListingClicked(val listingId: String) : FeedIntent
    public data object SellClicked : FeedIntent
    public data object MyListingsClicked : FeedIntent
    public data object OrdersClicked : FeedIntent
    public data object BackClicked : FeedIntent
}

public sealed interface FeedEffect
