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
