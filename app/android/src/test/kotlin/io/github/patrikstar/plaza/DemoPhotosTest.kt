package io.github.patrikstar.plaza

import io.github.patrikstar.plaza.app.demo.demoPhotoIds
import io.github.patrikstar.plaza.app.demophotos.ResourceDemoPhotos
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DemoPhotosTest {

    /** Robolectric makes a new Application for every test, and each one starts Koin. */
    @After
    fun stopTheGraph() = stopKoin()

    @Test
    fun everyPhotoOfTheDemoIsInTheApp() = runTest {
        val photos = ResourceDemoPhotos()
        for (id in demoPhotoIds) {
            assertEquals(id, "WEBP", photos.read(id).copyOfRange(8, 12).decodeToString())
        }
    }
}
