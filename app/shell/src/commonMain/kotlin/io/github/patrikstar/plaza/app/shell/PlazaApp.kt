package io.github.patrikstar.plaza.app.shell

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec
import coil3.compose.LocalPlatformContext
import io.github.patrikstar.plaza.app.shell.splash.AnimatedSplash
import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaMotion
import io.github.patrikstar.plaza.core.images.ServerImages
import io.github.patrikstar.plaza.core.navigation.AppStart
import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.ModalRoute
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import io.github.patrikstar.plaza.feature.settings.api.ThemeMode
import org.koin.compose.getKoin
import org.koin.compose.koinInject

/**
 * Root composable of the Android and iOS-Compose apps (ADR-016): [NavDisplay] renders the [Navigator]'s back stack.
 * The ViewModelStore decorator scopes `koinViewModel()` to its entry; without it every ViewModel would live as long
 * as the Activity.
 *
 * Theme and language come from Settings (ADR-025), the first screen from [AppStart] (ADR-028). Nothing is drawn
 * until both are known (a few milliseconds, under the splash screen), so the first frame never flashes the wrong
 * theme, language or screen. The first thing drawn is [AnimatedSplash], which continues the system splash screen; the
 * first screen is composed after it.
 *
 * @param entries passed in by the assembler, so the shell never depends on features.
 * @param tabs how each tab of the bar at the bottom looks (ADR-045); [appTabs] are the tabs themselves, from Koin.
 * @param gate stands around the screens and may cover them: the app lock (ADR-042). Keeps its content composed.
 * @param onDarkThemeChanged tells the platform which theme is drawn, e.g. for the color of Android's system bar icons.
 * @param onReadyToDraw called before the first frame with content: the platform can drop its splash screen.
 */
@Composable
public fun PlazaApp(
    entries: EntryProviderScope<Route>.() -> Unit,
    tabs: List<TabAppearance>,
    modifier: Modifier = Modifier,
    gate: @Composable (screens: @Composable () -> Unit) -> Unit = { screens -> screens() },
    navigator: Navigator = koinInject(),
    appTabs: List<AppTab> = getKoin().let { koin -> remember(koin) { koin.getAll() } },
    settingsSource: AppSettingsSource = koinInject(),
    appStart: AppStart = koinInject(),
    images: ServerImages = koinInject(),
    onDarkThemeChanged: (isDark: Boolean) -> Unit = {},
    onReadyToDraw: () -> Unit = {},
) {
    val allTabs = remember(appTabs) { AppTabs(appTabs, tabs) }
    val imageContext = LocalPlatformContext.current
    remember(images) { images.apply { install(imageContext) } }
    LaunchedEffect(appStart) { appStart.start() }
    // Saveable: a rotated Activity, or one the system restores from the recents, doesn't play the splash again.
    // Kept outside ProvideAppLanguage, which starts its content over when the language changes.
    var splashFinished by rememberSaveable { mutableStateOf(false) }
    val isStarted by appStart.isReady.collectAsStateWithLifecycle()
    val settings by settingsSource.settings.collectAsStateWithLifecycle(initialValue = null)
    val current = settings ?: return
    if (!isStarted) return
    val darkTheme = when (current.theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    LaunchedEffect(darkTheme) { onDarkThemeChanged(darkTheme) }
    LaunchedEffect(Unit) { onReadyToDraw() }

    ProvideAppLanguage(current.language.tag) {
        PlazaTheme(darkTheme = darkTheme) {
            Crossfade(targetState = splashFinished, animationSpec = tween(PlazaMotion.baseMillis)) { finished ->
                if (finished) {
                    gate { PlazaNavDisplay(entries, allTabs, navigator, modifier) }
                } else {
                    AnimatedSplash(onFinished = { splashFinished = true })
                }
            }
        }
    }
}

@Composable
private fun PlazaNavDisplay(
    entries: EntryProviderScope<Route>.() -> Unit,
    tabs: AppTabs,
    navigator: Navigator,
    modifier: Modifier,
) {
    val backStack by navigator.backStack.collectAsStateWithLifecycle()
    val tabCounts = tabs.collectCounts()
    // Built once: the registrations don't change at runtime. Modal routes get the sheet marker and tabs the bar here,
    // so features register them like any other screen.
    val entryProvider = remember(entries, tabs, tabCounts, navigator) {
        val provider = entryProvider(builder = entries)
        val framed: (Route) -> NavEntry<Route> = { route ->
            val entry = provider(route)
            when {
                route is ModalRoute -> entry.asModalSheet(route)
                tabs.isTab(route) -> entry.withTabBar(route, tabs, tabCounts, navigator)
                else -> entry
            }
        }
        framed
    }
    val sceneStrategy = remember { ModalSheetSceneStrategy<Route>() }
    val push = remember { defaultTransitionSpec<Route>() }
    val pop = remember { defaultPopTransitionSpec<Route>() }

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
        // Not in the tabs' metadata: a spec there may return null by its signature, but navigation3 1.2.0 casts the null
        // away, and Kotlin/Native then crashes. The JVM happens to survive it.
        transitionSpec = { tabTransition(initialState, targetState) ?: push() },
        popTransitionSpec = { tabTransition(initialState, targetState) ?: pop() },
        entryProvider = entryProvider,
    )
}
