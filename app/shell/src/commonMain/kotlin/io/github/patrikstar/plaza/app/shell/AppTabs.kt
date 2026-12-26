package io.github.patrikstar.plaza.app.shell

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTab
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTabBar
import io.github.patrikstar.plaza.core.designsystem.component.TabAppearance
import io.github.patrikstar.plaza.core.navigation.AppTab
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The tabs in the order of the bar (ADR-045). A tab without an appearance is a wiring bug, so it fails at once. */
internal class AppTabs(tabs: List<AppTab>, appearances: List<TabAppearance>) {
    val all: List<AppTab> = tabs.sortedBy { it.order }

    private val appearanceById = appearances.associateBy { it.id }

    init {
        val missing = all.map { it.id } - appearanceById.keys
        require(missing.isEmpty()) { "No TabAppearance for $missing: pass them to PlazaApp()" }
        require(all.distinctBy { it.id }.size == all.size) { "Two tabs share an id: ${all.map { it.id }}" }
    }

    fun appearance(tab: AppTab): TabAppearance = appearanceById.getValue(tab.id)

    fun isTab(route: Route): Boolean = all.any { it.route == route }

    /** Signed out, the stack starts on another screen, and Settings opened from there is no tab. */
    fun isBarShown(backStack: List<Route>): Boolean = backStack.first() == all.firstOrNull()?.route
}

/** The number of each tab by its id. Collected once for all tabs, so it is there at once on the next one. */
@Composable
internal fun AppTabs.collectCounts(): State<Map<String, Int>> = remember(this) {
    combine(
        all.map { tab ->
            tab.count
                // The bar works without a number; the tab itself shows what is wrong.
                .catch { emit(0) }
                .onStart { emit(0) }
                .map { count -> tab.id to count }
        },
    ) { it.toMap() }
}.collectAsStateWithLifecycle(emptyMap())

private const val TAB_KEY = "plaza.tab"

/** Marks the entry of a tab for [tabTransition]: entries don't expose their route. */
internal val tabMetadata: Map<String, Any> = mapOf(TAB_KEY to true)

/** Between tabs nothing moves (ADR-045); `null` for every other change of screens. */
internal fun tabTransition(from: Scene<Route>, to: Scene<Route>): ContentTransform? {
    val isBetweenTabs = listOf(from, to).all { scene -> scene.entries.lastOrNull()?.metadata?.get(TAB_KEY) == true }
    return if (isBetweenTabs) EnterTransition.None togetherWith ExitTransition.None else null
}

/**
 * The same entry with the bar under its screen. Every tab brings its own bar, so an inner screen slides over it like over the
 * rest.
 */
internal fun NavEntry<Route>.withTabBar(
    route: Route,
    tabs: AppTabs,
    counts: State<Map<String, Int>>,
    navigator: Navigator,
): NavEntry<Route> {
    val original = this
    return NavEntry(
        key = route,
        contentKey = original.contentKey,
        metadata = original.metadata + tabMetadata,
    ) {
        // Decided once: while signing out slides this screen away, it keeps its bar.
        val isBarShown = remember { tabs.isBarShown(navigator.backStack.value) }
        if (isBarShown) {
            Column {
                Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)) { original.Content() }
                TabBar(route, tabs, counts, navigator)
            }
        } else {
            original.Content()
        }
    }
}

@Composable
private fun TabBar(selected: Route, tabs: AppTabs, counts: State<Map<String, Int>>, navigator: Navigator) {
    val countById by counts
    PlazaTabBar(
        tabs.all.map { tab ->
            val appearance = tabs.appearance(tab)
            PlazaTab(
                title = stringResource(appearance.title),
                icon = painterResource(appearance.icon),
                isSelected = tab.route == selected,
                badge = countById[tab.id] ?: 0,
                onClick = { navigator.selectTab(tab.route) },
            )
        },
    )
}
