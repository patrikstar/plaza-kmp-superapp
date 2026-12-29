package io.github.patrikstar.plaza.core.designsystem.text

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_amount_error_fraction
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_amount_error_invalid
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_amount_error_not_positive
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_amount_error_required
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_amount_error_too_large
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_countries
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_date_long
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_date_short
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_months_in_date
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_retry
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.core.presentation.format.DateUi
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Copy that every mini-app shows the same way, so it is written and translated once. */
public object PlazaStrings {

    /** The message under an amount field. */
    @Composable
    public fun amountInputError(error: AmountInputError): String = stringResource(
        when (error) {
            AmountInputError.Required -> Res.string.plaza_amount_error_required
            AmountInputError.InvalidFormat -> Res.string.plaza_amount_error_invalid
            AmountInputError.TooManyFractionDigits -> Res.string.plaza_amount_error_fraction
            AmountInputError.NotPositive -> Res.string.plaza_amount_error_not_positive
            AmountInputError.TooLarge -> Res.string.plaza_amount_error_too_large
        },
    )

    /** [month] `1..12` as it reads inside a date ("19 December", Ukrainian "19 грудня"). */
    @Composable
    public fun monthInDate(month: Int): String = stringArrayResource(Res.array.plaza_months_in_date)[month - 1]

    /** "December 31, 1990" in the user's language. [month] is `1..12`. */
    @Composable
    public fun longDate(day: Int, month: Int, year: Int): String =
        stringResource(Res.string.plaza_date_long, day, monthInDate(month), year)

    @Composable
    public fun longDate(date: DateUi): String = longDate(date.day, date.month, date.year)

    /** "December 31": for a day whose year is clear. */
    @Composable
    public fun shortDate(date: DateUi): String =
        stringResource(Res.string.plaza_date_short, date.day, monthInDate(date.month))

    /** The countries Plaza serves (ADR-044), in the alphabetical order of the app's language. */
    internal val countries: List<CountryName>
        @Composable get() = stringArrayResource(Res.array.plaza_countries).map { CountryName(it.take(2), it.drop(3)) }

    /** [code] itself for a country without a translation. */
    @Composable
    public fun countryName(code: String): String = countries.firstOrNull { it.code == code }?.name ?: code

    @Composable
    public fun retry(): String = stringResource(Res.string.plaza_retry)
}

/** [code]: ISO 3166-1 alpha-2. */
internal data class CountryName(val code: String, val name: String)
