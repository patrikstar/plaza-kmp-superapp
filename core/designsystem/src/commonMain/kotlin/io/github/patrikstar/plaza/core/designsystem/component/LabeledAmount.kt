package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.MINUS_SIGN
import io.github.patrikstar.plaza.core.presentation.format.PLUS_SIGN

/**
 * A caption above an amount: "You are owed" / "+₴ 230,00".
 *
 * The caption is hidden from screen readers; the amount reads "You are owed ₴ 230,00" instead of "+₴ 230,00"
 * (screen readers announce "+" and "−" literally, and the words already carry the direction).
 */
@Composable
public fun LabeledAmount(
    label: String,
    formattedAmount: String,
    direction: AmountDirection,
    modifier: Modifier = Modifier,
    size: AmountSize = AmountSize.Row,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        // A hero amount gets the same gap as the rest of its card.
        verticalArrangement = Arrangement.spacedBy(if (size == AmountSize.Hero) PlazaSpacing.xs else 0.dp),
    ) {
        Text(
            text = label,
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
            modifier = Modifier.clearAndSetSemantics { },
        )
        AmountText(
            formattedAmount = formattedAmount,
            direction = direction,
            accessibilityLabel = amountAccessibilityLabel(label, formattedAmount),
            size = size,
        )
    }
}

/** "You are owed" + "+₴ 230,00" -> "You are owed ₴ 230,00": what screen readers should say for a labeled amount. */
public fun amountAccessibilityLabel(label: String, formattedAmount: String): String =
    "$label ${formattedAmount.withoutSign()}"

/** "+₴ 230,00" / "−₴ 1 450,00" -> "₴ 230,00". Only a leading sign is removed. */
public fun String.withoutSign(): String = when {
    startsWith(PLUS_SIGN) || startsWith(MINUS_SIGN) -> substring(1)
    else -> this
}

@Preview
@Composable
private fun LabeledAmountPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            LabeledAmount("You are owed", "+₴ 230,00", AmountDirection.Positive)
            LabeledAmount("You owe", "−₴ 1 450,00", AmountDirection.Negative)
            LabeledAmount(
                "You are owed",
                "+₴ 230,00",
                AmountDirection.Positive,
                size = AmountSize.Hero,
                horizontalAlignment = Alignment.Start,
            )
        }
    }
}
