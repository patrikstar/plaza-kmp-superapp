package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi

/**
 * SwiftUI assembler: starts Koin once at app start. In Swift: `KoinInitKt.doInitKoin()`
 * (Objective-C export prefixes `init…` functions with `do`). Swift never touches Koin itself (ADR-007).
 */
@Suppress("unused") // Called from Swift.
fun initKoin() {
    startKoin {
        modules(
            iosSwiftUIAppModule,
            corePresentationModule,
            splitDataModule,
            splitPresentationModule,
        )
    }
}

/** What only this assembler knows; also gives the Koin Compiler Plugin a local definition (KOIN-W013). */
private val iosSwiftUIAppModule: Module = module {
    single<AppInfo> { create(::iosSwiftUIAppInfo) }
    single<Navigator> { create(::appNavigator) }
}

/** One app-wide back stack; Split's group list is the start screen until the shell (tabs) exists (ADR-016). */
private fun appNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)

@OptIn(ExperimentalNativeApi::class)
private fun iosSwiftUIAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.IosSwiftUI,
    versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "unknown",
    isDebug = Platform.isDebugBinary,
)
