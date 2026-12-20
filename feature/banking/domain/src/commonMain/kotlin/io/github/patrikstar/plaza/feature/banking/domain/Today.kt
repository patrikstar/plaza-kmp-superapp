package io.github.patrikstar.plaza.feature.banking.domain

import kotlinx.datetime.LocalDate

/** Today's date where the user is. An interface, so tests pick the day. */
public fun interface Today {
    public operator fun invoke(): LocalDate
}
