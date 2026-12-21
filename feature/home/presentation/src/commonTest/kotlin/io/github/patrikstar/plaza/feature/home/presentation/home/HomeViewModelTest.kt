package io.github.patrikstar.plaza.feature.home.presentation.home

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.home.presentation.navigation.OpenSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest : MainDispatcherTest() {

    private val navigator = Navigator(HomeRoute.Home)
    private val noBadges = emptyList<MiniAppBadge>()
    private var settingsOpened = 0
    private val openSettings = OpenSettings { settingsOpened++ }

    @Test
    fun gearOpensSettings() {
        val viewModel = HomeViewModel(listOf(FakeMiniApp("split", order = 10)), noBadges, navigator, openSettings)

        viewModel.onIntent(HomeIntent.SettingsClicked)

        assertEquals(1, settingsOpened)
    }

    @Test
    fun tilesAreOrderedByOrder() {
        val viewModel =
            HomeViewModel(
                listOf(FakeMiniApp("rates", order = 20), FakeMiniApp("split", order = 10)),
                noBadges,
                navigator,
                openSettings,
            )

        assertEquals(listOf(MiniAppTile("split"), MiniAppTile("rates")), viewModel.state.value.tiles)
    }

    @Test
    fun tileOpensItsEntryRoute() {
        val split = FakeMiniApp("split", order = 10)
        val viewModel = HomeViewModel(listOf(split), noBadges, navigator, openSettings)

        viewModel.onIntent(HomeIntent.TileClicked("split"))

        assertEquals(listOf(HomeRoute.Home, split.entryRoute), navigator.backStack.value)
    }

    @Test
    fun unknownTileDoesNothing() {
        val viewModel = HomeViewModel(listOf(FakeMiniApp("split", order = 10)), noBadges, navigator, openSettings)

        viewModel.onIntent(HomeIntent.TileClicked("gone"))

        assertEquals(listOf<Route>(HomeRoute.Home), navigator.backStack.value)
    }

    @Test
    fun duplicateIdsFailFast() {
        assertFailsWith<IllegalArgumentException> {
            HomeViewModel(
                listOf(FakeMiniApp("split", order = 10), FakeMiniApp("split", order = 20)),
                noBadges,
                navigator,
                openSettings,
            )
        }
    }

    @Test
    fun aBadgeFollowsItsCountOnItsOwnTile() {
        val count = MutableStateFlow(2)
        val viewModel = HomeViewModel(
            listOf(FakeMiniApp("split", order = 10), FakeMiniApp("chat", order = 20)),
            listOf(FakeBadge("chat", count)),
            navigator,
            openSettings,
        )
        assertEquals(listOf(MiniAppTile("split"), MiniAppTile("chat", badge = 2)), viewModel.state.value.tiles)

        count.value = 0

        assertEquals(listOf(MiniAppTile("split"), MiniAppTile("chat")), viewModel.state.value.tiles)
    }

    @Test
    fun aBrokenBadgeLeavesTheTileWithoutOne() {
        val broken = flow<Int> { error("boom") }

        val viewModel =
            HomeViewModel(listOf(FakeMiniApp("chat", 10)), listOf(FakeBadge("chat", broken)), navigator, openSettings)

        assertEquals(listOf(MiniAppTile("chat")), viewModel.state.value.tiles)
    }

    private class FakeBadge(override val id: String, override val count: Flow<Int>) : MiniAppBadge

    private class FakeMiniApp(override val id: String, override val order: Int) : MiniApp {
        override val entryRoute: Route = FakeRoute(id)
    }

    private data class FakeRoute(val id: String) : Route
}
