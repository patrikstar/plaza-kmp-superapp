package io.github.patrikstar.plaza.core.images

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.network.NetworkClient
import coil3.network.NetworkFetcher
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.ktor3.asNetworkClient
import coil3.request.crossfade
import coil3.serviceLoaderEnabled
import io.github.patrikstar.plaza.core.network.ServerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Loads the pictures of our server as the signed-in user, and keeps them in memory and on the device (ADR-050). What is
 * under an address never changes, so a kept picture is never asked for again.
 */
public class ServerImages(private val server: ServerClient) {

    private val loader = MutableStateFlow<ImageLoader?>(null)

    /** From now on everything in the app that shows a picture uses this loader. Again it does nothing. */
    @OptIn(DelicateCoilApi::class, ExperimentalCoilApi::class)
    public fun install(context: PlatformContext) {
        if (loader.value != null) return
        val created = ImageLoader.Builder(context)
            // Otherwise Coil finds the Ktor module by itself and loads with a client that has no token.
            .serviceLoaderEnabled(false)
            .components { add(NetworkFetcher.Factory(networkClient = { CurrentServerClient(server) })) }
            .crossfade(true)
            .build()
        if (loader.compareAndSet(expect = null, update = created)) SingletonImageLoader.setUnsafe(created)
    }

    /** At sign-out nothing of the user's session stays on the device (ADR-034). */
    public suspend fun clear() {
        val loader = loader.value ?: return
        withContext(Dispatchers.Default) {
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
    }
}

/** Coil makes its client once, but ours is another one during a demo: it is asked for with every request. */
internal class CurrentServerClient(private val server: ServerClient) : NetworkClient {
    override suspend fun <T> executeRequest(
        request: NetworkRequest,
        block: suspend (response: NetworkResponse) -> T,
    ): T = server.http.asNetworkClient().executeRequest(request, block)
}
