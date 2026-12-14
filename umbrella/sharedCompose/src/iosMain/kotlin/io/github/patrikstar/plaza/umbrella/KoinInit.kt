package io.github.patrikstar.plaza.umbrella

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
 * iOS-Compose assembler (ADR-007): starts Koin with every module the app needs. Call once, at app start.
 *
 * Swift sees it as `KoinInitKt.doInitKoin()` — the Objective-C export adds a `do` prefix to functions whose name
 * starts with `init`, because `init…` methods are constructors in Objective-C.
 */
@Suppress("unused") // Called from Swift.
fun initKoin() {
    startKoin {
        modules(
            iosComposeAppModule,
            corePresentationModule,
            splitDataModule,
            splitPresentationModule,
        )
    }
}

/** What only this assembler knows; also gives the Koin Compiler Plugin a local definition (see KOIN-W013). */
private val iosComposeAppModule: Module = module {
    single<AppInfo> { create(::iosComposeAppInfo) }
    single<Navigator> { create(::appNavigator) }
}

/** One app-wide back stack; Split's group list is the start screen until the shell (tabs) exists (ADR-016). */
private fun appNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)

@OptIn(ExperimentalNativeApi::class)
private fun iosComposeAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.IosCompose,
    versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "unknown",
    isDebug = Platform.isDebugBinary,
)
