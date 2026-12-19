package io.github.patrikstar.plaza.feature.budget.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.presentation.format.AmountInputError
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryLabel
import io.github.patrikstar.plaza.feature.budget.presentation.TitleError
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.amount_error_fraction
import io.github.patrikstar.plaza.feature.budget.ui.resources.amount_error_invalid
import io.github.patrikstar.plaza.feature.budget.ui.resources.amount_error_not_positive
import io.github.patrikstar.plaza.feature.budget.ui.resources.amount_error_required
import io.github.patrikstar.plaza.feature.budget.ui.resources.amount_error_too_large
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_dining
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_entertainment
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_groceries
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_health
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_housing
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_other
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_shopping
import io.github.patrikstar.plaza.feature.budget.ui.resources.category_transport
import io.github.patrikstar.plaza.feature.budget.ui.resources.month_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.months
import io.github.patrikstar.plaza.feature.budget.ui.resources.months_in_date
import io.github.patrikstar.plaza.feature.budget.ui.resources.name_error_required
import io.github.patrikstar.plaza.feature.budget.ui.resources.name_error_too_long
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** A preset's localized name; a custom category (or a preset from a newer app version) shows its stored name. */
@Composable
internal fun CategoryLabel.displayName(): String = presetName(presetKey)?.let { stringResource(it) } ?: name

private fun presetName(key: String?): StringResource? = when (key) {
    "groceries" -> Res.string.category_groceries
    "dining" -> Res.string.category_dining
    "transport" -> Res.string.category_transport
    "housing" -> Res.string.category_housing
    "health" -> Res.string.category_health
    "entertainment" -> Res.string.category_entertainment
    "shopping" -> Res.string.category_shopping
    "other" -> Res.string.category_other
    else -> null
}

/** The chart color of a category: `color.chart.series1..8` (ADR-026). */
@Composable
internal fun categoryColor(colorIndex: Int): Color {
    val colors = PlazaTheme.colors
    return when (colorIndex.mod(CHART_SERIES_COUNT)) {
        0 -> colors.chartSeries1
        1 -> colors.chartSeries2
        2 -> colors.chartSeries3
        3 -> colors.chartSeries4
        4 -> colors.chartSeries5
        5 -> colors.chartSeries6
        6 -> colors.chartSeries7
        else -> colors.chartSeries8
    }
}

private const val CHART_SERIES_COUNT = 8

/** [month] `1..12`. */
@Composable
internal fun monthName(month: Int): String = stringArrayResource(Res.array.months)[month - 1]

/** [month] `1..12`, as it reads inside a date. */
@Composable
internal fun monthNameInDate(month: Int): String = stringArrayResource(Res.array.months_in_date)[month - 1]

@Composable
internal fun monthTitle(year: Int, month: Int): String = stringResource(Res.string.month_title, monthName(month), year)

@Composable
internal fun titleErrorText(error: TitleError, maxLength: Int): String = when (error) {
    TitleError.Required -> stringResource(Res.string.name_error_required)
    TitleError.TooLong -> stringResource(Res.string.name_error_too_long, maxLength)
}

@Composable
internal fun amountErrorText(error: AmountInputError): String = when (error) {
    AmountInputError.Required -> stringResource(Res.string.amount_error_required)
    AmountInputError.InvalidFormat -> stringResource(Res.string.amount_error_invalid)
    AmountInputError.TooManyFractionDigits -> stringResource(Res.string.amount_error_fraction)
    AmountInputError.NotPositive -> stringResource(Res.string.amount_error_not_positive)
    AmountInputError.TooLarge -> stringResource(Res.string.amount_error_too_large)
}
