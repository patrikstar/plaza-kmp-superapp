package io.github.patrikstar.plaza.core.common

/**
 * Facts about the running app build. Only an assembler knows them (Android `BuildConfig`, iOS bundle Info.plist),
 * so each assembler provides it to DI; shared code just consumes it (User-Agent, logging, analytics).
 */
public data class AppInfo(
    val platform: Platform,
    val versionName: String,
    val isDebug: Boolean,
) {
    public enum class Platform { Android, IosCompose, IosSwiftUI }
}
