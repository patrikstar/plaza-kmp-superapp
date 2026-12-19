package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.shared.kernel.Money

public data class CategoryId(val value: Long)

/**
 * Where an expense goes. A [preset] category is created with the budget; its name is localized by each UI, so
 * [name] is empty and it can't be renamed. A custom one has the [name] the user typed.
 *
 * @property colorIndex the chart color, `0 until CATEGORY_COLOR_COUNT`: kept, so a category keeps its color.
 * @property monthlyLimit `null`: no limit, spending is only shown.
 */
public data class BudgetCategory(
    val id: CategoryId,
    val name: String,
    val preset: CategoryPreset?,
    val colorIndex: Int,
    val monthlyLimit: Money?,
) {
    init {
        require(preset != null || name.isNotBlank()) { "A custom category needs a name" }
        require(colorIndex in 0 until CATEGORY_COLOR_COUNT) { "No chart color $colorIndex" }
        require(monthlyLimit == null || monthlyLimit.isPositive) { "A limit is positive, was $monthlyLimit" }
    }
}

/** How many chart colors the design system has (`color.chart.series1..8`). */
public const val CATEGORY_COLOR_COUNT: Int = 8

/** The categories every budget starts with, in this order. [key] is stored: never renamed once released. */
public enum class CategoryPreset(public val key: String) {
    Groceries("groceries"),
    Dining("dining"),
    Transport("transport"),
    Housing("housing"),
    Health("health"),
    Entertainment("entertainment"),
    Shopping("shopping"),
    Other("other"),
    ;

    public companion object {
        /** `null` for a key from a newer app version: shown as a custom category with its stored name. */
        public fun byKey(key: String): CategoryPreset? = entries.firstOrNull { it.key == key }
    }
}
