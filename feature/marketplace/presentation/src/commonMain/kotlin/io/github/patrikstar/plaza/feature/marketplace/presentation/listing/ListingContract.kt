package io.github.patrikstar.plaza.feature.marketplace.presentation.listing

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingStatusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.MarketplaceDayUi

/**
 * @property descriptionText not just `description`: every Objective-C object has one already, so Swift would get another name.
 * @property photoUrls the cover first.
 * @property orderId of my purchase or sale of it; `null` for none, or a cancelled one.
 */
public data class ListingUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val price: String = "",
    val descriptionText: String = "",
    val category: CategoryUi = CategoryUi.Other,
    val condition: ConditionUi = ConditionUi.Used,
    val city: String = "",
    val sellerName: String = "",
    val isMine: Boolean = false,
    val photoUrls: List<String> = emptyList(),
    val publishedOn: MarketplaceDayUi? = null,
    val status: ListingStatusUi = ListingStatusUi.Active,
    val orderId: String? = null,
) {
    val canBuy: Boolean get() = !isLoading && !isMine && status == ListingStatusUi.Active && orderId == null

    /** Not while somebody's money is held for it, and a sale stays what it was. */
    val canEdit: Boolean get() = !isLoading && isMine && status == ListingStatusUi.Active

    val canTakeDown: Boolean get() = !isLoading && isMine && status != ListingStatusUi.Reserved
}

public sealed interface ListingIntent {
    public data object BuyClicked : ListingIntent
    public data object OrderClicked : ListingIntent

    /** @property text to start from, in the user's language. */
    public data class WriteClicked(val text: String) : ListingIntent
    public data object EditClicked : ListingIntent
    public data object TakeDownClicked : ListingIntent
    public data object TakeDownConfirmed : ListingIntent
    public data object BackClicked : ListingIntent
}

public sealed interface ListingEffect

public sealed interface ListingDialog : ScreenDialog.FeatureDialog {
    public data class ConfirmTakeDown(val title: String) : ListingDialog

    /** Somebody has just paid for it, so it stays. */
    public data object Reserved : ListingDialog
}
