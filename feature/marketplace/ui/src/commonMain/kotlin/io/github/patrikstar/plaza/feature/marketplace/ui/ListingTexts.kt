package io.github.patrikstar.plaza.feature.marketplace.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.feature.marketplace.presentation.CategoryUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ConditionUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingItem
import io.github.patrikstar.plaza.feature.marketplace.presentation.ListingStatusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.MarketplaceDayUi
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_books
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_clothes
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_electronics
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_home
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_kids
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_other
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_sport
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.category_transport
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.condition_new
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.condition_used
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.date_today
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.date_yesterday
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_open
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_status_reserved
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.listing_status_sold
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun categoryText(category: CategoryUi): String = stringResource(
    when (category) {
        CategoryUi.Electronics -> Res.string.category_electronics
        CategoryUi.Home -> Res.string.category_home
        CategoryUi.Clothes -> Res.string.category_clothes
        CategoryUi.Kids -> Res.string.category_kids
        CategoryUi.Sport -> Res.string.category_sport
        CategoryUi.Transport -> Res.string.category_transport
        CategoryUi.Books -> Res.string.category_books
        CategoryUi.Other -> Res.string.category_other
    },
)

@Composable
internal fun conditionText(condition: ConditionUi): String = stringResource(
    when (condition) {
        ConditionUi.New -> Res.string.condition_new
        ConditionUi.Used -> Res.string.condition_used
    },
)

/** `null` while it is for sale: that needs no words. */
@Composable
internal fun listingStatusText(status: ListingStatusUi): String? = when (status) {
    ListingStatusUi.Active -> null
    ListingStatusUi.Reserved -> stringResource(Res.string.listing_status_reserved)
    ListingStatusUi.Sold -> stringResource(Res.string.listing_status_sold)
}

@Composable
internal fun dayText(day: MarketplaceDayUi): String = when {
    day.isToday -> stringResource(Res.string.date_today)
    day.isYesterday -> stringResource(Res.string.date_yesterday)
    else -> longDayText(day)
}

/** Inside a sentence. */
@Composable
internal fun longDayText(day: MarketplaceDayUi): String = PlazaStrings.longDate(day.day, day.month, day.year)

/** One choice of several, as a chip with nothing but text. */
@Composable
internal fun TextChip(text: String, selected: Boolean, onClick: () -> Unit) {
    PlazaFilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}

/** A listing as a row: the photo, the title, the status, the price and the city. */
@Composable
internal fun ListingRow(item: ListingItem, onClick: () -> Unit) {
    PlazaListRow(
        title = item.title,
        subtitle = listOfNotNull(listingStatusText(item.status), item.price, item.city).joinToString(" · "),
        onClick = onClick,
        onClickLabel = stringResource(Res.string.listing_open),
        leading = { RowPhoto(item.coverUrl) },
    )
}

/** @param url `null` when the photo is gone. */
@Composable
internal fun RowPhoto(url: String?) {
    PlazaPhoto(
        url = url.orEmpty(),
        contentDescription = null,
        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(PlazaRadius.sm)),
    )
}
