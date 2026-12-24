package io.github.patrikstar.plaza.feature.budget.presentation

import io.github.patrikstar.plaza.feature.budget.domain.BudgetCategory

/**
 * A category's name as the UI shows it: a preset by [presetKey] (`groceries`, `dining`, … localized by each UI),
 * a custom one by [name]. [colorIndex] picks the chart color, `0..7`.
 */
public data class CategoryLabel(
    val presetKey: String?,
    val name: String,
    val colorIndex: Int,
)

/** A category to pick in a form. */
public data class CategoryOption(
    val id: Long,
    val label: CategoryLabel,
)

internal fun BudgetCategory.toLabel(): CategoryLabel =
    CategoryLabel(presetKey = preset?.key, name = name, colorIndex = colorIndex)

internal fun BudgetCategory.toOption(): CategoryOption = CategoryOption(id = id.value, label = toLabel())

/** [code]: ADR-009 field validation code. */
public enum class BudgetTitleError(public val code: String) {
    Required("validation.required"),
    TooLong("validation.too_long"),
}

/** Titles and category names fit one line of a list row. */
public const val NAME_MAX_LENGTH: Int = 40

internal fun validateTitle(text: String): BudgetTitleError? {
    val trimmed = text.trim()
    return when {
        trimmed.isEmpty() -> BudgetTitleError.Required
        trimmed.length > NAME_MAX_LENGTH -> BudgetTitleError.TooLong
        else -> null
    }
}
