package io.github.patrikstar.plaza.core.designsystem.window

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Material's dialog around a date picker, which also knows the lock over the app ([ScreensGuard]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun PlazaDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalScreensGuard.current.isHidden) return
    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = Modifier.reportsUserActions(),
        dismissButton = dismissButton,
        content = content,
    )
}

/** Material's date pickers count in UTC milliseconds, everything else in days. */
public fun epochDayToPickerMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

public fun pickerMillisToEpochDay(millis: Long): Long = millis.floorDiv(MILLIS_PER_DAY)

private const val MILLIS_PER_DAY = 86_400_000L
