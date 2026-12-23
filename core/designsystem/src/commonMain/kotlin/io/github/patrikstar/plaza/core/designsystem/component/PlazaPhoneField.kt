package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber

/**
 * A phone number, grouped while it is typed as its country does it (ADR-044). [value] has no spaces: a plus and digits, or
 * only digits until the user adds a country code.
 *
 * When [value] changes from outside, such as by the country the user picks, the cursor goes to its end.
 */
@Composable
public fun PlazaPhoneField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    PlazaTextField(
        value = shown,
        onValueChange = { input ->
            val phone = input.onlyPhone()
            typed = phone
            if (phone.text != value) onValueChange(phone.text)
        },
        label = label,
        modifier = modifier.semantics { contentType = ContentType.PhoneNumber },
        errorText = errorText,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = imeAction),
        keyboardActions = keyboardActions,
        visualTransformation = PhoneTransformation,
    )
}

/** Also what is pasted or filled in may have spaces, hyphens and brackets. */
internal fun TextFieldValue.onlyPhone(): TextFieldValue {
    val kept = text.onlyPhone()
    return if (kept == text) this else TextFieldValue(kept, TextRange(text.take(selection.end).onlyPhone().length))
}

private fun String.onlyPhone(): String {
    val signs = filter { it in '0'..'9' || it == '+' }
    return signs.take(1) + signs.drop(1).filter { it != '+' }
}

private object PhoneTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val formatted = PhoneNumber.format(text.text)
        return TransformedText(AnnotatedString(formatted), SpacesMapping(formatted))
    }
}

/** Between a text and [formatted], which is the same text with spaces. */
internal class SpacesMapping(private val formatted: String) : OffsetMapping {

    override fun originalToTransformed(offset: Int): Int {
        var position = 0
        var passed = 0
        while (passed < offset && position < formatted.length) {
            if (formatted[position] != ' ') passed++
            position++
        }
        return position
    }

    override fun transformedToOriginal(offset: Int): Int = formatted.take(offset).count { it != ' ' }
}

@Preview
@Composable
private fun PlazaPhoneFieldPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaPhoneField(value = "+380501234567", onValueChange = {}, label = "Phone number")
    }
}
