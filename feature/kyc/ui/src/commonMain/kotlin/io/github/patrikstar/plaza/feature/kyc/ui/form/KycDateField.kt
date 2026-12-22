package io.github.patrikstar.plaza.feature.kyc.ui.form

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycDateUi
import io.github.patrikstar.plaza.feature.kyc.ui.resources.Res
import io.github.patrikstar.plaza.feature.kyc.ui.resources.date_cancel
import io.github.patrikstar.plaza.feature.kyc.ui.resources.date_long
import io.github.patrikstar.plaza.feature.kyc.ui.resources.date_pick
import io.github.patrikstar.plaza.feature.kyc.ui.resources.date_select
import org.jetbrains.compose.resources.stringResource

/** Looks like the text fields around it, but a tap opens the date picker. */
@Composable
internal fun KycDateField(date: KycDateUi?, label: String, errorText: String?, onSelect: (epochDay: Long) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val text = date?.let { dateText(it) }.orEmpty()
    Box {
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
                    onClickLabel = stringResource(Res.string.date_pick),
                    role = Role.Button,
                    onClick = { isPicking = true },
                )
                .semantics {
                    contentDescription = if (text.isEmpty()) label else "$label, $text"
                    if (errorText != null) error(errorText)
                },
        )
    }
    if (isPicking) KycDatePicker(date, onSelect, onClose = { isPicking = false })
}

/** "31 December 1990" in the user's language. */
@Composable
internal fun dateText(date: KycDateUi): String =
    stringResource(Res.string.date_long, date.day, PlazaStrings.monthInDate(date.month), date.year)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KycDatePicker(date: KycDateUi?, onSelect: (Long) -> Unit, onClose: () -> Unit) {
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date?.epochDay?.times(MILLIS_PER_DAY),
        yearRange = YEARS,
        // Typing is faster than going back thirty years in a calendar.
        initialDisplayMode = DisplayMode.Input,
    )
    val selected = picker.selectedDateMillis?.floorDiv(MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let(onSelect)
                    onClose()
                },
                enabled = selected != null,
            ) { Text(stringResource(Res.string.date_select)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.date_cancel)) } },
    ) { DatePicker(picker) }
}

/** The picker counts in UTC milliseconds, the ViewModel in days. */
private const val MILLIS_PER_DAY = 86_400_000L

/** Birthdays and documents alike. */
private val YEARS = 1900..2100
