package io.github.patrikstar.plaza.app.shell

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import io.github.patrikstar.plaza.core.designsystem.window.LocalScreensGuard
import io.github.patrikstar.plaza.core.designsystem.window.PlazaModalSheet
import io.github.patrikstar.plaza.core.designsystem.window.rememberPlazaSheetState
import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Route
import kotlinx.coroutines.flow.first

/**
 * Shows the top back stack entry in a [PlazaModalSheet] over the entries below it, when its route is a
 * [ModalRoute] (ADR-018). Any other top entry is left to the next strategy (NavDisplay's single pane).
 *
 * Navigation 3 entries don't expose their key, so the shell marks modal entries with [metadata] when it creates them
 * (see [asModalSheet]); features don't need to know how a modal route is presented.
 *
 * A modal above a modal works too: the overlaid entries are again resolved by the strategies, giving a sheet over a
 * sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class ModalSheetSceneStrategy<T : Any> : SceneStrategy<T> {

    /**
     * Sheet states by entry, so a scene can hide its sheet with the slide-down animation when the Navigator closes
     * it (Save / Cancel) — not only when the user swipes it away. Scene objects are recomputed on every back stack
     * change; this map (in a strategy `remember`ed by the shell) outlives them.
     */
    private val sheetStates = mutableMapOf<Any, SheetState>()

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val top = entries.lastOrNull() ?: return null
        if (top.metadata[MODAL_SHEET_KEY] != true) return null
        val below = entries.dropLast(1)
        return ModalSheetScene(
            entry = top,
            previousEntries = below,
            overlaidEntries = below,
            onDismiss = onBack,
            sheetStates = sheetStates,
        )
    }

    companion object {
        private const val MODAL_SHEET_KEY = "plaza.modalSheet"

        /** [metadata] of an entry this strategy shows as a sheet. */
        val metadata: Map<String, Any> = mapOf(MODAL_SHEET_KEY to true)
    }
}

/**
 * The same entry, marked to be shown as a sheet: same key and content key (so state and ViewModel scoping are
 * unchanged), the metadata of [ModalSheetSceneStrategy] added.
 */
internal fun NavEntry<Route>.asModalSheet(route: ModalRoute): NavEntry<Route> {
    val original = this
    return NavEntry(
        key = route,
        contentKey = original.contentKey,
        metadata = original.metadata + ModalSheetSceneStrategy.metadata,
    ) { original.Content() }
}

@OptIn(ExperimentalMaterial3Api::class)
private class ModalSheetScene<T : Any>(
    private val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    private val onDismiss: () -> Unit,
    private val sheetStates: MutableMap<Any, SheetState>,
) : OverlayScene<T> {

    override val key: Any = entry.contentKey

    override val entries: List<NavEntry<T>> = listOf(entry)

    override val content: @Composable () -> Unit = {
        // Not drawn under the app lock (ADR-042). Afterwards it slides in again, with a new state.
        if (!LocalScreensGuard.current.isHidden) {
            val sheetState = rememberPlazaSheetState()
            DisposableEffect(sheetState) { onDispose { sheetStates.remove(key) } }
            LaunchedEffect(sheetState) {
                snapshotFlow { sheetState.isVisible }.first { it }
                sheetStates[key] = sheetState
            }
            PlazaModalSheet(
                // Swipe down, tap on the scrim, system back: the sheet has already animated away → pop the entry.
                onDismissRequest = onDismiss,
                sheetState = sheetState,
            ) {
                entry.Content()
            }
        }
    }

    /**
     * The Navigator popped the entry (Save, Cancel): slide the sheet down before it leaves the composition. Only a sheet the user
     * sees: when the session ends under the app lock, the sheet is about to open again, and that would cancel `hide()` and
     * leave it on the screen.
     */
    override suspend fun onRemove() {
        sheetStates.remove(key)?.hide()
    }

    override fun equals(other: Any?): Boolean =
        other is ModalSheetScene<*> && entry == other.entry && previousEntries == other.previousEntries

    override fun hashCode(): Int = 31 * entry.hashCode() + previousEntries.hashCode()
}
