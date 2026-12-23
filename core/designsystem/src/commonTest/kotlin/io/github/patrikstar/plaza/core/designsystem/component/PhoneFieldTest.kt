package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

class PhoneFieldTest {

    @Test
    fun onlyDigitsAndALeadingPlusStay() {
        fun kept(text: String) = TextFieldValue(text, TextRange(text.length)).onlyPhone().text

        assertEquals("+380501234567", kept("+38 (050) 123-45-67"))
        assertEquals("0501234567", kept("050+123 45 67"))
        assertEquals("", kept("abc"))
    }

    @Test
    fun theCursorStaysAfterTheSameDigit() {
        val pasted = TextFieldValue("+38 050 12", TextRange(7))

        assertEquals(TextFieldValue("+3805012", TextRange(6)), pasted.onlyPhone())
    }

    @Test
    fun theCursorSkipsTheSpaces() {
        val mapping = SpacesMapping("+380 50 123")

        assertEquals(listOf(0, 4, 6, 7, 11), listOf(0, 4, 5, 6, 9).map(mapping::originalToTransformed))
        assertEquals(listOf(0, 4, 4, 5, 9), listOf(0, 4, 5, 6, 11).map(mapping::transformedToOriginal))
    }

    @Test
    fun everyPositionIsInsideTheOtherText() {
        val formatted = "+380 50 123 45 67"
        val mapping = SpacesMapping(formatted)
        val length = formatted.count { it != ' ' }

        assertEquals(
            (0..length).toList(),
            (0..length).map {
                mapping.transformedToOriginal(mapping.originalToTransformed(it))
            },
        )
        assertEquals(formatted.length, mapping.originalToTransformed(length))
    }
}
