package io.github.patrikstar.plaza.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class InitialsTest {
    @Test
    fun takesTheFirstAndTheLastWord() {
        assertEquals("OK", "Olena Koval".initials())
        assertEquals("OK", " olena  Maria koval ".initials())
        assertEquals("О", "Олена".initials())
        assertEquals("", " ".initials())
    }
}
