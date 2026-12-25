package io.github.patrikstar.plaza.di

import android.content.Context
import android.os.Build
import io.github.patrikstar.plaza.BuildConfig
import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.demophotos.ResourceDemoPhotos
import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.network.ServerAddress
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * What only the Android assembler knows. The Koin Compiler Plugin also needs a local definition here to validate
 * the graph (KOIN-W013).
 */
internal val androidAppModule: Module = module {
    single<AppInfo> { create(::androidAppInfo) }
    single<DemoPhotos> { create(::demoPhotos) }
    single<DataStoreDirectory> { create(::androidDataStoreDirectory) }
    single<DatabaseDirectory> { create(::androidDatabaseDirectory) }
    single<ServerAddress> { create(::serverAddress) }
}

/** App-private storage, removed with the app; `allowBackup=false` keeps it out of device backups. */
private fun androidDataStoreDirectory(context: Context): DataStoreDirectory =
    DataStoreDirectory(context.filesDir.resolve("datastore").absolutePath)

/**
 * Android's own databases folder (what `Context.getDatabasePath` uses), so system tools such as App Inspection find
 * the files. The driver creates the file, not the folder: it doesn't exist before the first database.
 */
private fun androidDatabaseDirectory(context: Context): DatabaseDirectory {
    val directory = context.filesDir.resolveSibling("databases").apply { mkdirs() }
    return DatabaseDirectory(directory.absolutePath)
}

private fun serverAddress(): ServerAddress = ServerAddress(BuildConfig.SERVER_URL)

private fun demoPhotos(): DemoPhotos = ResourceDemoPhotos()

private fun androidAppInfo(): AppInfo = AppInfo(
    platform = AppInfo.Platform.Android,
    versionName = BuildConfig.VERSION_NAME,
    isDebug = BuildConfig.DEBUG,
    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
)
