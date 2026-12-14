package io.github.patrikstar.plaza.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class LabeledAmountTest {

    @Test
    fun plusSignIsRemoved() {
        assertEquals("₴ 230,00", "+₴ 230,00".withoutSign())
    }

    @Test
    fun trueMinusSignIsRemoved() {
        assertEquals("₴ 1 450,00", "−₴ 1 450,00".withoutSign())
    }

    @Test
    fun unsignedAmountIsUnchanged() {
        assertEquals("₴ 1 600,00", "₴ 1 600,00".withoutSign())
    }

    @Test
    fun onlyLeadingSignIsRemoved() {
        assertEquals("€ 1+2", "€ 1+2".withoutSign())
    }

    @Test
    fun accessibilityLabelReadsWordsInsteadOfSign() {
        assertEquals("You owe ₴ 1 450,00", amountAccessibilityLabel("You owe", "−₴ 1 450,00"))
    }
}
