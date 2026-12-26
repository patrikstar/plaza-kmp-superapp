package io.github.patrikstar.plaza.umbrella.shared

import coil3.PlatformContext
import io.github.patrikstar.plaza.core.common.toNSData
import io.github.patrikstar.plaza.core.images.ServerImages
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import platform.Foundation.NSData

/** The pictures of our server (ADR-050): only the app's own client has the access token they need. */
object Pictures : KoinComponent {
    /** The file, from the device if it was loaded before. `null` when it can't be loaded. */
    suspend fun read(url: String): NSData? =
        get<ServerImages>().read(PlatformContext.INSTANCE, url)?.toNSData()
}
