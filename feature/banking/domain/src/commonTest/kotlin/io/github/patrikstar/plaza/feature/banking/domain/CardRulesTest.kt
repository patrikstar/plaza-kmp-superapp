package io.github.patrikstar.plaza.feature.banking.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardRulesTest {

    @Test
    fun aCardNeedsNoName() {
        assertNull(CardRules.normalizeName("  "))
        assertEquals("Online", CardRules.normalizeName(" Online "))
    }

    @Test
    fun spacesAroundANameDoNotCount() {
        assertFalse(CardRules.isNameTooLong(" ${"a".repeat(CardRules.MAX_NAME_LENGTH)} "))
        assertTrue(CardRules.isNameTooLong("a".repeat(CardRules.MAX_NAME_LENGTH + 1)))
    }
}
