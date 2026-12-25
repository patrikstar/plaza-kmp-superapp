package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.graph.plazaModule
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.common.iosAppInfo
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
    single<DemoPhotos> { create(::noDemoPhotos) }
    single<DataStoreDirectory> { create(::iosDataStoreDirectory) }
    single<DatabaseDirectory> { create(::iosDatabaseDirectory) }
    single<ServerAddress> { create(::iosServerAddress) }
}

/** The marketplace has no SwiftUI screens yet (ADR-050); they will bring the photos in the app's own bundle. */
private fun noDemoPhotos(): DemoPhotos = DemoPhotos { null }

private fun iosSwiftUIAppInfo(): AppInfo = iosAppInfo(AppInfo.Platform.IosSwiftUI)
