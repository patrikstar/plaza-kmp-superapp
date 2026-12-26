package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.graph.plazaModule
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.common.iosAppInfo
import io.github.patrikstar.plaza.core.common.toByteArray
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.database.iosDatabaseDirectory
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.iosDataStoreDirectory
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.iosServerAddress
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfURL

/**
 * SwiftUI assembler: starts Koin once at app start. In Swift: `KoinInitKt.doInitKoin()`
 * (Objective-C export prefixes `init…` functions with `do`). Swift never touches Koin itself (ADR-007).
 */
@Suppress("unused") // Called from Swift.
fun initKoin() {
    startKoin {
        modules(
            iosSwiftUIAppModule,
            plazaModule,
        )
    }
}

/** What only this assembler knows; also gives the Koin Compiler Plugin a local definition (KOIN-W013). */
private val iosSwiftUIAppModule: Module = module {
    single<AppInfo> { create(::iosSwiftUIAppInfo) }
    single<DemoPhotos> { create(::bundledDemoPhotos) }
    single<DataStoreDirectory> { create(::iosDataStoreDirectory) }
    single<DatabaseDirectory> { create(::iosDatabaseDirectory) }
    single<ServerAddress> { create(::iosServerAddress) }
}

/** The Xcode project puts the files of `app/demoPhotos` into this app's bundle: it has no Compose resources (ADR-050). */
private fun bundledDemoPhotos(): DemoPhotos = DemoPhotos { id ->
    NSBundle.mainBundle.URLForResource(id, withExtension = "webp")?.let(NSData::dataWithContentsOfURL)?.toByteArray()
}

private fun iosSwiftUIAppInfo(): AppInfo = iosAppInfo(AppInfo.Platform.IosSwiftUI)
