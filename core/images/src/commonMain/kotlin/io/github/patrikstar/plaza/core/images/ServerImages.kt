package io.github.patrikstar.plaza.core.images

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.network.CacheStrategy
import coil3.network.ConcurrentRequestStrategy
import coil3.network.ConnectivityChecker
import coil3.network.NetworkClient
import coil3.network.NetworkFetcher
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.ktor3.asNetworkClient
import coil3.request.Options
import coil3.request.crossfade
import coil3.serviceLoaderEnabled
import io.github.patrikstar.plaza.core.network.ServerClient
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM

/**
 * Loads the pictures of our server as the signed-in user, and keeps them in memory and on the device (ADR-050). What is
 * under an address never changes, so a kept picture is never asked for again.
 */
@OptIn(ExperimentalCoilApi::class)
public class ServerImages(private val server: ServerClient) {

    private val loader = MutableStateFlow<ImageLoader?>(null)

    /** From now on everything in the app that shows a picture uses this loader. Again it does nothing. */
    @OptIn(DelicateCoilApi::class)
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

    private val filesDirectory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "plaza_pictures"

    /** Only for [read]: a loader has a cache of its own. */
    private val files = lazy {
        DiskCache.Builder().directory(filesDirectory).build()
    }

    /**
     * The file of one picture, for an app that draws it without Coil: SwiftUI. It is kept on the device, but not in
     * memory. `null` when it can't be loaded.
     */
    public suspend fun read(context: PlatformContext, url: String): ByteArray? = withContext(Dispatchers.Default) {
        try {
            val fetcher = NetworkFetcher(
                url = url,
                options = Options(context),
                networkClient = lazy { CurrentServerClient(server) },
                diskCache = files,
                cacheStrategy = lazyOf(CacheStrategy.DEFAULT),
                connectivityChecker = lazy { ConnectivityChecker(context) },
                concurrentRequestStrategy = lazyOf(ConcurrentRequestStrategy.UNCOORDINATED),
            )
            (fetcher.fetch() as? SourceFetchResult)?.source?.use { it.source().readByteArray() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Whatever it was, there is no picture. An exception would crash the app when it reaches Swift.
            null
        }
    }

    /** At sign-out nothing of the user's session stays on the device (ADR-034). */
    public suspend fun clear() {
        withContext(Dispatchers.Default) {
            loader.value?.memoryCache?.clear()
            loader.value?.diskCache?.clear()
            // From an earlier start of the app, too.
            if (FileSystem.SYSTEM.exists(filesDirectory)) files.value.clear()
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
