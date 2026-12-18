package io.github.patrikstar.plaza.di

import io.github.patrikstar.plaza.BuildConfig
import io.github.patrikstar.plaza.core.common.AppInfo
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * What only the Android assembler knows. The Koin Compiler Plugin also needs a local definition here to validate
 * the graph (KOIN-W013).
 */
internal val androidAppModule: Module = module {
    single<AppInfo> { create(::androidAppInfo) }
}

private fun androidAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.Android,
    versionName = BuildConfig.VERSION_NAME,
    isDebug = BuildConfig.DEBUG,
)
