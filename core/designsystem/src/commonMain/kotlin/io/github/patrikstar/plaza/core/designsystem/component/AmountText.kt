package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme

/** Whether money comes in (you are owed / income) or goes out (you owe / expense). */
public enum class AmountDirection { Positive, Negative, Neutral }

public enum class AmountSize { Hero, Row }

/**
 * A money amount.
 *
 * The design system does not format money: [formattedAmount] arrives ready from presentation
 * (locale, currency, sign — e.g. "+₴ 350,00" or "−₴ 120,00" with a real minus U+2212).
 * Fintech rules (ADR-010):
 * - color is never the only signal: the sign is part of the text;
 * - screen readers get a full sentence ([accessibilityLabel], e.g. "You are owed 350 hryvnias")
 *   instead of symbols.
 */
@Composable
public fun AmountText(
    formattedAmount: String,
    direction: AmountDirection,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    size: AmountSize = AmountSize.Row,
) {
    val colors = PlazaTheme.colors
    Text(
        text = formattedAmount,
        style = when (size) {
            AmountSize.Hero -> PlazaTheme.typography.amountHero
            AmountSize.Row -> PlazaTheme.typography.amountRow
        },
        color = when (direction) {
            AmountDirection.Positive -> colors.amountPositive
            AmountDirection.Negative -> colors.amountNegative
            AmountDirection.Neutral -> colors.textPrimary
        },
        modifier = modifier.clearAndSetSemantics { contentDescription = accessibilityLabel },
    )
}

@Preview
@Composable
private fun AmountTextPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            AmountText(
                "₴ 12 480,50",
                AmountDirection.Neutral,
                "Balance 12480 hryvnias 50 kopiyok",
                size = AmountSize.Hero,
            )
            AmountText("+₴ 350,00", AmountDirection.Positive, "You are owed 350 hryvnias")
            AmountText("−₴ 120,00", AmountDirection.Negative, "You owe 120 hryvnias")
        }
    }
}
