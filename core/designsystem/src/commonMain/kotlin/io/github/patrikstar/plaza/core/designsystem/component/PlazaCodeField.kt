package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.reportingTyping

private val CellSize = 48.dp

/**
 * A one-time code: one box per digit over a single hidden text field, so paste, autofill from SMS / email and the
 * keyboard's suggestion strip work as with any field. [value] holds digits only; filtering is the caller's (the
 * ViewModel's) job. The SwiftUI twin is a `TextField` with `.oneTimeCode` content type drawn the same way.
 *
 * [errorText] `null` = valid; otherwise the boxes turn the error color and the text appears below them.
 */
@Composable
public fun PlazaCodeField(
    value: String,
    length: Int,
    onValueChange: (String) -> Unit,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    val errorColor = MaterialTheme.colorScheme.error
    // The whole field, error text included, is the text field: `modifier` (focus, size) applies to what takes input.
    BasicTextField(
        value = value,
        onValueChange = reportingTyping(onValueChange),
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = modifier.semantics {
            contentDescription = accessibilityLabel
            if (errorText != null) error(errorText)
        },
        decorationBox = { _ ->
            Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                    repeat(length) { index ->
                        val isCurrent = enabled && index == value.length
                        CodeCell(
                            digit = value.getOrNull(index),
                            isCurrent = isCurrent,
                            borderColor = when {
                                errorText != null -> errorColor
                                isCurrent -> PlazaTheme.colors.brandPrimary
                                else -> PlazaTheme.colors.borderSubtle
                            },
                        )
                    }
                }
                if (errorText != null) {
                    Text(errorText, style = PlazaTheme.typography.caption, color = errorColor)
                }
            }
        },
    )
}

@Composable
private fun CodeCell(digit: Char?, isCurrent: Boolean, borderColor: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(CellSize)
            .border(
                width = if (isCurrent) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(PlazaRadius.md),
            ),
    ) {
        Text(
            text = digit?.toString().orEmpty(),
            style = PlazaTheme.typography.title,
            color = PlazaTheme.colors.textPrimary,
        )
    }
}

@Preview
@Composable
private fun PlazaCodeFieldPreview() {
    PlazaTheme(darkTheme = true) {
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
            PlazaCodeField(value = "123", length = 6, onValueChange = {}, accessibilityLabel = "Code")
            PlazaCodeField(
                value = "000000",
                length = 6,
                onValueChange = {},
                accessibilityLabel = "Code",
                errorText = "Wrong code",
            )
        }
    }
}
