package io.github.patrikstar.plaza.feature.marketplace.presentation.mine

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.toItem

/** What I sell (ADR-050). A listing is changed and taken down on its own screen. */
public class MyListingsViewModel internal constructor(
    private val repository: MarketplaceRepository,
    moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<MyListingsUiState, MyListingsIntent, MyListingsEffect>(MyListingsUiState()) {

    init {
        repository.observeMine().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { mine ->
                reduce { copy(isLoading = false, listings = mine.map { it.toItem(moneyFormatter) }) }
            },
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: MyListingsIntent) {
        when (intent) {
            is MyListingsIntent.ListingClicked -> navigator.navigate(MarketplaceRoute.Listing(intent.listingId))
            MyListingsIntent.SellClicked -> navigator.navigate(MarketplaceRoute.Form())
            MyListingsIntent.BackClicked -> navigator.back()
        }
    }
}
