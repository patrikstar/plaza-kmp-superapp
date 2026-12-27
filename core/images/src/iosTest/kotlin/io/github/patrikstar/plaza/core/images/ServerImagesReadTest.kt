package io.github.patrikstar.plaza.core.images

import coil3.PlatformContext
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.ServerClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Only on iOS: SwiftUI is the one that reads files. */
class ServerImagesReadTest {

    private var requests = 0
    private var isThere = true

    private val images = ServerImages(
        ServerClient(
            HttpClient(
                MockEngine {
                    requests++
                    if (isThere) respond(PICTURE) else respondError(HttpStatusCode.NotFound)
                },
            ),
            ServerAddress("http://localhost"),
        ) { null },
    )

    private suspend fun read() = images.read(PlatformContext.INSTANCE, "http://localhost/photo")

    @Test
    fun aPictureIsLoadedOnceUntilSignOut() = runTest {
        images.clear()

        assertContentEquals(PICTURE, read())
        assertContentEquals(PICTURE, read())
        assertEquals(1, requests)

        images.clear()
        assertContentEquals(PICTURE, read())
        assertEquals(2, requests)
        images.clear()
    }

    @Test
    fun aPictureThatIsGoneIsNull() = runTest {
        images.clear()
        isThere = false

        assertNull(read())
        images.clear()
    }

    private companion object {
        val PICTURE = byteArrayOf(1, 2, 3)
    }
}
