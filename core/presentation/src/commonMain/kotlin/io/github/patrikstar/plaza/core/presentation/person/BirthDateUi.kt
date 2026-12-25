package io.github.patrikstar.plaza.core.presentation.person

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** [month] `1..12`; [epochDay] (days since 1970-01-01) is what date pickers count in. */
public data class BirthDateUi(val epochDay: Long, val year: Int, val month: Int, val day: Int)

public fun LocalDate.toUi(): BirthDateUi =
    BirthDateUi(epochDay = toEpochDays(), year = year, month = month.number, day = day)
