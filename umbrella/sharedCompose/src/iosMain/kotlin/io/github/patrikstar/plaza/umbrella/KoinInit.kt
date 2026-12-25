package io.github.patrikstar.plaza.umbrella

import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.demophotos.ResourceDemoPhotos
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
 * iOS-Compose assembler (ADR-007): starts Koin with its own module and the shared `plazaModule` (app:graph). Call once, at app start.
 *
 * Swift sees it as `KoinInitKt.doInitKoin()` — the Objective-C export adds a `do` prefix to functions whose name
 * starts with `init`, because `init…` methods are constructors in Objective-C.
 */
@Suppress("unused") // Called from Swift.
fun initKoin() {
    startKoin {
        modules(
            iosComposeAppModule,
            plazaModule,
        )
    }
}

/** What only this assembler knows; also gives the Koin Compiler Plugin a local definition (see KOIN-W013). */
private val iosComposeAppModule: Module = module {
    single<AppInfo> { create(::iosComposeAppInfo) }
    single<DemoPhotos> { create(::demoPhotos) }
    single<DataStoreDirectory> { create(::iosDataStoreDirectory) }
    single<DatabaseDirectory> { create(::iosDatabaseDirectory) }
    single<ServerAddress> { create(::iosServerAddress) }
}

private fun demoPhotos(): DemoPhotos = ResourceDemoPhotos()

private fun iosComposeAppInfo(): AppInfo = iosAppInfo(AppInfo.Platform.IosCompose)
