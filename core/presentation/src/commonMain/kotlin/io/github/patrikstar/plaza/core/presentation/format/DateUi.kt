package io.github.patrikstar.plaza.core.presentation.format

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** A day for the UIs to write in the user's language. [month] is `1..12`. */
public data class DateUi(val year: Int, val month: Int, val day: Int)

public fun LocalDate.toUi(): DateUi = DateUi(year, month.number, day)
