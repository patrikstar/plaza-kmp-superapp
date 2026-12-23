package io.github.patrikstar.plaza.feature.banking.presentation.overview

import kotlinx.datetime.LocalTime

/** What to greet the user with. */
public enum class PartOfDay {
    Morning,
    Afternoon,
    Evening,
}

/** The night counts as evening: nobody is greeted with "Good night". */
internal fun LocalTime.partOfDay(): PartOfDay = when (hour) {
    in MORNING_HOURS -> PartOfDay.Morning
    in AFTERNOON_HOURS -> PartOfDay.Afternoon
    else -> PartOfDay.Evening
}

private val MORNING_HOURS = 5..11
private val AFTERNOON_HOURS = 12..17
