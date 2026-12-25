package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.window.reportingTyping

/**
 * A form field, of a single line unless [maxLines] says otherwise: Material 3 outlined text field with Plaza shape and
 * type (colors come from the theme's Material color scheme). The SwiftUI twin is a system `TextField` inside a `Form` section.
 *
 * [errorText] `null` = valid; otherwise it replaces the supporting text and the field is drawn in the error color.
 * [suffix]: a unit after the value, e.g. the currency code. [visualTransformation] and [trailing] are for fields
 * built on this one, such as [PlazaPasswordField]. [readOnly]: a value to see and copy, not to change here.
 */
@Composable
public fun PlazaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    suffix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    readOnly: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = reportingTyping(onValueChange),
        modifier = modifier.fillMaxWidth(),
        readOnly = readOnly,
        label = { Text(label) },
        suffix = suffix?.let {
            { Text(it, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textSecondary) }
        },
        supportingText = errorText?.let { { Text(it) } },
        isError = errorText != null,
        singleLine = maxLines == 1,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        trailingIcon = trailing,
        textStyle = PlazaTheme.typography.body,
        shape = RoundedCornerShape(PlazaRadius.md),
    )
}

/** The same for a field that decides where the cursor goes. */
@Composable
internal fun PlazaTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = reportingTyping(onValueChange),
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = errorText?.let { { Text(it) } },
        isError = errorText != null,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        textStyle = PlazaTheme.typography.body,
        shape = RoundedCornerShape(PlazaRadius.md),
    )
}

@Preview
@Composable
private fun PlazaTextFieldPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            PlazaTextField(value = "Taxi", onValueChange = {}, label = "Title")
            PlazaTextField(
                value = "12,345",
                onValueChange = {},
                label = "Amount",
                suffix = "UAH",
                errorText = "Use at most 2 digits after the separator",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
    }
}
