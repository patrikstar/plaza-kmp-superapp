package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * A card row: [title] (up to two lines), [subtitle] below it, an optional [leading] slot (a [TintTile],
 * an avatar) and an optional [trailing] one (amount, balance).
 *
 * - [onClick] makes the whole card one clickable element with a ripple clipped to its shape; screen readers announce
 *   "…, double-tap to [onClickLabel]".
 * - [contentDescription] replaces what screen readers read for the whole row (e.g. "Hotel, Paid by you, ₴ 1 600,00")
 *   when the visible pieces don't make a good sentence on their own.
 */
@Composable
public fun PlazaListRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentDescription: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(PlazaRadius.lg)
    PlazaCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .then(
                if (contentDescription != null) {
                    Modifier.clearAndSetSemantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        RowContent(title, subtitle, leading, trailing)
    }
}

/** Rows that belong together in one card, with dividers: a short list, such as my accounts. */
@Composable
public fun <T> PlazaRowGroup(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(PlazaRadius.lg),
        color = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = PlazaSpacing.md),
                        color = PlazaTheme.colors.borderSubtle,
                    )
                }
                row(item)
            }
        }
    }
}

/** A row of a [PlazaRowGroup]: a [PlazaListRow] without its own card. */
@Composable
public fun PlazaGroupedRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onClickLabel: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .clearAndSetSemantics { this.contentDescription = contentDescription }
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.sm),
    ) {
        RowContent(title, subtitle, leading, trailing)
    }
}

@Composable
private fun RowContent(
    title: String,
    subtitle: String,
    leading: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
) {
    // With a large system font the amount leaves no width for the title, so it moves under it (ADR-010: 200%).
    val isStacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(PlazaSpacing.sm))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = PlazaTheme.typography.rowTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = subtitle, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            if (isStacked) trailing?.invoke()
        }
        if (trailing != null && !isStacked) {
            Spacer(Modifier.width(PlazaSpacing.sm))
            trailing()
        }
    }
}

private const val STACKED_FONT_SCALE = 1.5f

@Preview
@Composable
private fun PlazaListRowPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaListRow(title = "Weekend in Lviv", subtitle = "4 members", onClick = {}, onClickLabel = "Open group") {
            LabeledAmount(label = "You are owed", formattedAmount = "+₴ 230,00", direction = AmountDirection.Positive)
        }
    }
}
