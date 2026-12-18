package io.github.patrikstar.plaza.core.common

import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi

/**
 * [AppInfo] of an iOS app, read from the main bundle's Info.plist. Both iOS assemblers (iOS-Compose, SwiftUI)
 * call it with their own [platform], so the reading lives in one place.
 */
@OptIn(ExperimentalNativeApi::class)
public fun iosAppInfo(platform: AppInfo.Platform): AppInfo = AppInfo(
    platform = platform,
    versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "unknown",
    isDebug = Platform.isDebugBinary,
)
