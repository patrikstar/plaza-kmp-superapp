package io.github.patrikstar.plaza.feature.marketplace.presentation.listing

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi

/** @property photoUrls the cover first. */
public data class ListingUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val price: String = "",
    val description: String = "",
    val category: CategoryUi = CategoryUi.Other,
    val condition: ConditionUi = ConditionUi.Used,
    val city: String = "",
    val sellerName: String = "",
    val isMine: Boolean = false,
    val photoUrls: List<String> = emptyList(),
    val publishedOn: ListingDay? = null,
)

/** @property month 1 to 12. */
public data class ListingDay(
    val year: Int,
    val month: Int,
    val day: Int,
    val isToday: Boolean,
    val isYesterday: Boolean,
)

public sealed interface ListingIntent {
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
}
