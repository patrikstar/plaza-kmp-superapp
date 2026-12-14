package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * A card row: [title] (up to two lines), [subtitle] below it, an optional [trailing] slot (amount, balance).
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = PlazaTheme.typography.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = subtitle, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
            if (trailing != null) {
                Spacer(Modifier.width(PlazaSpacing.sm))
                trailing()
            }
        }
    }
}

@Preview
@Composable
private fun PlazaListRowPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaListRow(title = "Weekend in Lviv", subtitle = "4 members", onClick = {}, onClickLabel = "Open group") {
            LabeledAmount(label = "You are owed", formattedAmount = "+₴ 230,00", direction = AmountDirection.Positive)
        }
    }
}
