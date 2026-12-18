package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** A content container on `surface.default` with a subtle border (dark theme has no shadows to separate layers). */
@Composable
public fun PlazaCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(PlazaRadius.lg),
        color = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
        border = BorderStroke(1.dp, PlazaTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PlazaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            content = content,
        )
    }
}

@Preview
@Composable
private fun PlazaCardPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaCard {
            Text("Total balance", style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            AmountText(
                "₴ 12 480,50",
                AmountDirection.Neutral,
                "Balance 12480 hryvnias 50 kopiyok",
                size = AmountSize.Hero,
            )
        }
    }
}
