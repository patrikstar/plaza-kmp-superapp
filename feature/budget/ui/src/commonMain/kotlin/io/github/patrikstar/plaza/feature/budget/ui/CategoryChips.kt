package io.github.patrikstar.plaza.feature.budget.ui

import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.feature.budget.presentation.CategoryOption
import io.github.patrikstar.plaza.feature.budget.ui.month.ColorDot

/** One chip per category, with its chart color, for the expense form and the Split import. */
@Composable
internal fun FlowRowScope.categoryChips(
    categories: List<CategoryOption>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    categories.forEach { option ->
        PlazaFilterChip(
            selected = option.id == selectedId,
            onClick = { onSelect(option.id) },
            label = { Text(option.label.displayName()) },
            leadingIcon = { ColorDot(option.label) },
        )
    }
}
