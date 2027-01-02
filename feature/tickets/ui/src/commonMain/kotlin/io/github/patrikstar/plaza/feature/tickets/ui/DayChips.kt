package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.DayItem
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_today
import io.github.patrikstar.plaza.feature.tickets.ui.resources.search_tomorrow
import org.jetbrains.compose.resources.stringResource

/** One day of several, today first. */
@Composable
internal fun DayChips(days: List<DayItem>, selected: Long?, onSelect: (epochDay: Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        items(days, key = { it.epochDay }) { day ->
            val text = when (day.daysLeft) {
                0 -> stringResource(Res.string.search_today)
                1 -> stringResource(Res.string.search_tomorrow)
                else -> PlazaStrings.shortDate(day.date)
            }
            PlazaFilterChip(text, selected = day.epochDay == selected) { onSelect(day.epochDay) }
        }
    }
}
