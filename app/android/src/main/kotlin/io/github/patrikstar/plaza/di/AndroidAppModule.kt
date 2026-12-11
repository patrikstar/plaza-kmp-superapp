package io.github.patrikstar.plaza.di

import io.github.patrikstar.plaza.BuildConfig
import io.github.patrikstar.plaza.core.common.AppInfo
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
}

private fun androidAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.Android,
    versionName = BuildConfig.VERSION_NAME,
    isDebug = BuildConfig.DEBUG,
)
