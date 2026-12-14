package io.github.patrikstar.plaza.di

import io.github.patrikstar.plaza.BuildConfig
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Definitions only the Android assembler can provide.
 *
 * Also required by the Koin Compiler Plugin 1.2.x: the full-graph check for `startKoin` runs only from a module
 * that declares at least one DSL definition itself (warning KOIN-W013). With this module, the graph assembled in
 * PlazaApplication is validated at compile time.
 */
internal val androidAppModule: Module = module {
    single<AppInfo> { create(::androidAppInfo) }
    single<Navigator> { create(::appNavigator) }
}

/** One app-wide back stack; Split's group list is the start screen until the shell (tabs) exists (ADR-016). */
private fun appNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)

private fun androidAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.Android,
    versionName = BuildConfig.VERSION_NAME,
    isDebug = BuildConfig.DEBUG,
)
