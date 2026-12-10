package io.github.patrikstar.plaza.umbrella

import androidx.compose.ui.window.ComposeUIViewController
import io.github.patrikstar.plaza.app.catalog.CatalogScreen
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import platform.UIKit.UIViewController

/**
 * Entry point for the iOS-Compose app. In Swift: `MainViewControllerKt.MainViewController()`
 * (top-level Kotlin functions are exported as static methods of a `<FileName>Kt` class).
 *
 * ComposeUIViewController hosts the whole Compose UI inside one UIKit view controller;
 * SwiftUI embeds it via UIViewControllerRepresentable.
 */
@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(): UIViewController = ComposeUIViewController {
    PlazaTheme {
        CatalogScreen()
    }
}
