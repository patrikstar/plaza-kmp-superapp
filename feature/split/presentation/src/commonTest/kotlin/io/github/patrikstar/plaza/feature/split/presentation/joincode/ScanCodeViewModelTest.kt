package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class ScanCodeViewModelTest : MainDispatcherTest() {

    @Test
    fun theFirstCodeOfAGroupTakesThePlaceOfTheCamera() {
        val navigator = Navigator(SplitRoute.Groups).apply { navigate(SplitRoute.ScanCode) }
        val viewModel = ScanCodeViewModel(navigator)

        viewModel.onIntent(ScanCodeIntent.CodeScanned("https://example.com"))
        assertTrue(viewModel.state.value.isForeignCode)
        assertEquals(SplitRoute.ScanCode, navigator.current)

        viewModel.onIntent(ScanCodeIntent.CodeScanned("plaza://split/join/one"))
        viewModel.onIntent(ScanCodeIntent.CodeScanned("plaza://split/join/two"))
        assertEquals(listOf(SplitRoute.Groups, SplitRoute.JoinGroup("one")), navigator.backStack.value)
    }
}
