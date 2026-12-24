package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** [PlazaFilterChip]s that wrap onto the next line when they don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun PlazaChipRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) { content() }
}
