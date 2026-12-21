package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_new_count
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.stringResource

/** How many new things there are (unread messages): "3", "99+". Draws nothing for `0`. */
@Composable
public fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val description = stringResource(Res.string.plaza_new_count, count)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(PlazaTheme.colors.brandPrimary, CircleShape)
            .defaultMinSize(minWidth = BadgeSize, minHeight = BadgeSize)
            .padding(horizontal = PlazaSpacing.xs)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(
            text = if (count > MAX_SHOWN) "$MAX_SHOWN+" else count.toString(),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.onBrand,
        )
    }
}

private val BadgeSize = 24.dp
private const val MAX_SHOWN = 99

@Preview
@Composable
private fun CountBadgePreview() {
    PlazaTheme(darkTheme = true) {
        Row {
            CountBadge(3)
            CountBadge(120)
        }
    }
}
