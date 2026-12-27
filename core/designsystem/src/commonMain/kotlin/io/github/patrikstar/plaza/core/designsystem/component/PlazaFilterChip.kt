package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** One choice of several: a filled pill, tinted when [selected]. */
@Composable
public fun PlazaFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = PlazaTheme.colors.surfaceMuted,
            labelColor = PlazaTheme.colors.textPrimary,
            selectedContainerColor = PlazaTheme.colors.tintIndigo,
            selectedLabelColor = PlazaTheme.colors.onTintIndigo,
        ),
    )
}

/** A chip with nothing but [text]. */
@Composable
public fun PlazaFilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    PlazaFilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}

@Preview
@Composable
private fun PlazaFilterChipPreview() {
    PlazaTheme(darkTheme = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
            PlazaFilterChip("All", selected = true, onClick = {})
            PlazaFilterChip("Money in", selected = false, onClick = {})
        }
    }
}
