package io.github.patrikstar.plaza.core.testing

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * Base class for ViewModel tests. `viewModelScope` runs on Main, and unit tests have no main thread: an unconfined
 * test dispatcher takes its place, so every update happens right away (JVM and iOS alike).
 */
@OptIn(ExperimentalCoroutinesApi::class)
public abstract class MainDispatcherTest {
    @BeforeTest
    public fun setMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    public fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }
}
