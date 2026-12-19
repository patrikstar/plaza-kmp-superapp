package io.github.patrikstar.plaza.feature.home.presentation.home

import io.github.patrikstar.plaza.core.navigation.MiniApp
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.home.presentation.navigation.OpenSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val navigator = Navigator(HomeRoute.Home)
    private var settingsOpened = 0
    private val openSettings = OpenSettings { settingsOpened++ }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun gearOpensSettings() {
        val viewModel = HomeViewModel(listOf(FakeMiniApp("split", order = 10)), navigator, openSettings)

        viewModel.onIntent(HomeIntent.SettingsClicked)

        assertEquals(1, settingsOpened)
    }

    @Test
    fun tilesAreOrderedByOrder() {
        val viewModel =
            HomeViewModel(
                listOf(FakeMiniApp("rates", order = 20), FakeMiniApp("split", order = 10)),
                navigator,
                openSettings,
            )

        assertEquals(listOf(MiniAppTile("split"), MiniAppTile("rates")), viewModel.state.value.tiles)
    }

    @Test
    fun tileOpensItsEntryRoute() {
        val split = FakeMiniApp("split", order = 10)
        val viewModel = HomeViewModel(listOf(split), navigator, openSettings)

        viewModel.onIntent(HomeIntent.TileClicked("split"))

        assertEquals(listOf(HomeRoute.Home, split.entryRoute), navigator.backStack.value)
    }

    @Test
    fun unknownTileDoesNothing() {
        val viewModel = HomeViewModel(listOf(FakeMiniApp("split", order = 10)), navigator, openSettings)

        viewModel.onIntent(HomeIntent.TileClicked("gone"))

        assertEquals(listOf<Route>(HomeRoute.Home), navigator.backStack.value)
    }

    @Test
    fun duplicateIdsFailFast() {
        assertFailsWith<IllegalArgumentException> {
            HomeViewModel(
                listOf(FakeMiniApp("split", order = 10), FakeMiniApp("split", order = 20)),
                navigator,
                openSettings,
            )
        }
    }

    private class FakeMiniApp(override val id: String, override val order: Int) : MiniApp {
        override val entryRoute: Route = FakeRoute(id)
    }

    private data class FakeRoute(val id: String) : Route
}
