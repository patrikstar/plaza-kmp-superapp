package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.app.graph.plazaFeaturesModule
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.common.iosAppInfo
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.database.iosDatabaseDirectory
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.iosDataStoreDirectory
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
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
            plazaFeaturesModule,
        )
    }
}

/** What only this assembler knows; also gives the Koin Compiler Plugin a local definition (KOIN-W013). */
private val iosSwiftUIAppModule: Module = module {
    single<AppInfo> { create(::iosSwiftUIAppInfo) }
    single<DataStoreDirectory> { create(::iosDataStoreDirectory) }
    single<DatabaseDirectory> { create(::iosDatabaseDirectory) }
    single<ServerAddress> { create(::iosServerAddress) }

    // No sign-in screens in SwiftUI yet (deferred, ROADMAP): it starts in Split, not on `AuthRoute.SignIn`.
    single<Navigator> { create(::splitFirstNavigator) }
}

private fun splitFirstNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)

private fun iosSwiftUIAppInfo(): AppInfo = iosAppInfo(AppInfo.Platform.IosSwiftUI)
