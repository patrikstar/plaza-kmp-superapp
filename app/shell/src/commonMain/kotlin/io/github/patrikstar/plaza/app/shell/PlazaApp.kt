package io.github.patrikstar.plaza.app.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import org.koin.compose.koinInject

/**
 * Root composable of the Android and iOS-Compose apps (ADR-016).
 *
 * The shared [Navigator] owns the back stack; Navigation 3's [NavDisplay] only renders it:
 * - push/pop come from ViewModels through the Navigator → a new list → NavDisplay animates the change;
 * - system back / predictive back (Android) and the iOS-Compose back gesture call `onBack` → `navigator.back()`.
 *   At the root NavDisplay doesn't intercept back, so Android closes the activity as usual.
 *
 * Entry decorators, per back stack entry:
 * - saveable state holder: `rememberSaveable` state (scroll position…) survives while the entry is on the stack;
 * - ViewModelStore: `koinViewModel()` inside an entry is scoped to THAT entry and cleared when it is popped
 *   (without it every screen's ViewModel would live as long as the Activity).
 *
 * @param entries every feature's `Route → screen` registrations, e.g. `{ splitEntries() }`. Passed in by the
 * assembler so the shell never depends on features.
 */
@Composable
public fun PlazaApp(
    entries: EntryProviderScope<Route>.() -> Unit,
    modifier: Modifier = Modifier,
    navigator: Navigator = koinInject(),
) {
    val backStack by navigator.backStack.collectAsStateWithLifecycle()
    // Built once: the registrations don't change at runtime.
    val entryProvider = remember(entries) { entryProvider(builder = entries) }

    PlazaTheme {
        NavDisplay(
            backStack = backStack,
            modifier = modifier,
            onBack = { navigator.back() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider,
        )
    }
}
