package io.github.patrikstar.plaza.core.designsystem.window

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import kotlinx.coroutines.launch

/**
 * The only bottom sheet screens may use: it knows the lock over the app ([ScreensGuard]). Opens from hidden straight to fully
 * expanded: a form with a keyboard has no use for the half-open state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun PlazaModalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberPlazaSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalScreensGuard.current.isHidden) return
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        Column(Modifier.reportsUserActions(), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun rememberPlazaSheetState(): SheetState =
    rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))

/**
 * For a sheet that is a part of its screen's state: slides [sheet] away, then runs the given action, which removes it.
 * Removing it first would cut the animation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun rememberHideThen(sheet: SheetState): (action: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return { action -> scope.launch { sheet.hide() }.invokeOnCompletion { action() } }
}
