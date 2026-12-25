package io.github.patrikstar.plaza.core.images

import coil3.annotation.ExperimentalCoilApi
import coil3.network.NetworkRequest
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.ServerClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoilApi::class)
class CurrentServerClientTest {

    /** Coil keeps its client for the whole life of the app, but a demo may start and end meanwhile. */
    @Test
    fun picturesComeFromTheServerInUse() = runTest {
        val asked = mutableListOf<String>()
        fun client(name: String) = HttpClient(MockEngine) {
            engine {
                addHandler {
                    asked += name
                    respond("")
                }
            }
        }
        var demo: HttpClient? = null
        val images = CurrentServerClient(ServerClient(client("server"), ServerAddress("http://localhost"), { demo }))
        suspend fun load() = images.executeRequest(NetworkRequest("http://localhost/photo")) {}

        load()
        demo = client("demo")
        load()
        demo = null
        load()

        assertEquals(listOf("server", "demo", "server"), asked)
    }
}
