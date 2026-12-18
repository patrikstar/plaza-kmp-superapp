package io.github.patrikstar.plaza.app.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import org.koin.compose.koinInject

/**
 * Root composable of the Android and iOS-Compose apps (ADR-016): [NavDisplay] renders the [Navigator]'s back stack.
 * The ViewModelStore decorator scopes `koinViewModel()` to its entry; without it every ViewModel would live as long
 * as the Activity.
 *
 * @param entries passed in by the assembler, so the shell never depends on features.
 */
@Composable
public fun PlazaApp(
    entries: EntryProviderScope<Route>.() -> Unit,
    modifier: Modifier = Modifier,
    navigator: Navigator = koinInject(),
) {
    val backStack by navigator.backStack.collectAsStateWithLifecycle()
    // Built once: the registrations don't change at runtime. Modal routes get the sheet marker here, so features
    // register them like any other screen.
    val entryProvider = remember(entries) {
        val provider = entryProvider(builder = entries)
        val withModals: (Route) -> NavEntry<Route> = { route ->
            val entry = provider(route)
            if (route is ModalRoute) entry.asModalSheet(route) else entry
        }
        withModals
    }
    val sceneStrategy = remember { ModalSheetSceneStrategy<Route>() }

    PlazaTheme {
        NavDisplay(
            backStack = backStack,
            modifier = modifier,
            onBack = { navigator.back() },
            // Falls back to NavDisplay's single pane for every non-modal top entry.
            sceneStrategies = listOf(sceneStrategy),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider,
        )
    }
}
