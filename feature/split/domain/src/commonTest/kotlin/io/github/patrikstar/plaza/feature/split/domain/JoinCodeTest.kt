package io.github.patrikstar.plaza.feature.split.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JoinCodeTest {

    @Test
    fun theLinkOfACodeLeadsBackToIt() {
        val code = JoinCode("kJ3_x-9")

        assertEquals("plaza://split/join/kJ3_x-9", code.link)
        assertEquals(code, JoinCode.fromLink(code.link))
    }

    @Test
    fun otherQrCodesAreNotOurs() {
        val others = listOf(
            "https://example.com/split/join/kJ3",
            "plaza://split/join/",
            "plaza://split/join/a b",
            "plaza://split/join/a/b",
            "plaza://split/join/" + "a".repeat(65),
        )

        others.forEach { assertNull(JoinCode.fromLink(it), it) }
    }
}
