package io.github.patrikstar.plaza.feature.marketplace.presentation.mine

import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingItem

public data class MyListingsUiState(
    val isLoading: Boolean = true,
    val listings: List<ListingItem> = emptyList(),
)

public sealed interface MyListingsIntent {
    public data class ListingClicked(val listingId: String) : MyListingsIntent
    public data object SellClicked : MyListingsIntent
    public data object BackClicked : MyListingsIntent
}

public sealed interface MyListingsEffect
