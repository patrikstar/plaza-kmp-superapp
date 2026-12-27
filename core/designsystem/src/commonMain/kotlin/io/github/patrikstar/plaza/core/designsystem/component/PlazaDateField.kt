package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_cancel
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_date_pick
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_date_select
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.window.PlazaDatePickerDialog
import io.github.patrikstar.plaza.core.designsystem.window.epochDayToPickerMillis
import io.github.patrikstar.plaza.core.designsystem.window.pickerMillisToEpochDay
import org.jetbrains.compose.resources.stringResource

/**
 * Looks like the text fields around it, but a tap opens the date picker.
 *
 * @param epochDay the date in days since 1970-01-01; `null` while none is chosen.
 * @param text the same date as the user reads it, or empty.
 */
@Composable
public fun PlazaDateField(
    epochDay: Long?,
    text: String,
    label: String,
    onSelect: (epochDay: Long) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        PlazaTextField(
            value = text,
            onValueChange = {},
            label = label,
            // The box over it is the button; the field only draws.
            modifier = Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {},
            errorText = errorText,
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(
                    onClickLabel = stringResource(Res.string.plaza_date_pick),
                    role = Role.Button,
                    onClick = { isPicking = true },
                )
                .semantics {
                    contentDescription = if (text.isEmpty()) label else "$label, $text"
                    if (errorText != null) error(errorText)
                },
        )
    }
    if (isPicking) PlazaDatePicker(epochDay, onSelect, onClose = { isPicking = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlazaDatePicker(epochDay: Long?, onSelect: (Long) -> Unit, onClose: () -> Unit) {
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = epochDay?.let(::epochDayToPickerMillis),
        yearRange = YEARS,
        // Typing is faster than going back thirty years in a calendar.
        initialDisplayMode = DisplayMode.Input,
    )
    val selected = picker.selectedDateMillis?.let(::pickerMillisToEpochDay)
    PlazaDatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let(onSelect)
                    onClose()
                },
                enabled = selected != null,
            ) { Text(stringResource(Res.string.plaza_date_select)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.plaza_cancel)) } },
    ) { DatePicker(picker) }
}

/** Birthdays and documents alike. */
private val YEARS = 1900..2100

@Preview
@Composable
private fun PlazaDateFieldPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaDateField(epochDay = null, text = "", label = "Date of birth", onSelect = {}, errorText = "Pick a date")
    }
}
