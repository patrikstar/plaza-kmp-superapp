package io.github.patrikstar.plaza.di

import android.content.Context
import io.github.patrikstar.plaza.BuildConfig
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * What only the Android assembler knows. The Koin Compiler Plugin also needs a local definition here to validate
 * the graph (KOIN-W013).
 */
internal val androidAppModule: Module = module {
    single<AppInfo> { create(::androidAppInfo) }
    single<DataStoreDirectory> { create(::androidDataStoreDirectory) }
}

/** App-private storage, removed with the app; `allowBackup=false` keeps it out of device backups. */
private fun androidDataStoreDirectory(context: Context): DataStoreDirectory =
    DataStoreDirectory(context.filesDir.resolve("datastore").absolutePath)

private fun androidAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.Android,
    versionName = BuildConfig.VERSION_NAME,
    isDebug = BuildConfig.DEBUG,
)
