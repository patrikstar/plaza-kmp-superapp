import io.github.patrikstar.plaza.buildlogic.tokens.GenerateDesignTokensTask

plugins {
    alias(libs.plugins.plaza.kmp.compose)
    // Generates PlazaColors/Typography/Dimens/Motion/Fonts into commonMain from design/tokens (ADR-010).
    alias(libs.plugins.plaza.design.tokens)
}

compose.resources {
    // Must match DesignTokensGenerator.RESOURCES_PACKAGE (generated PlazaFonts.kt imports Res from here).
    packageOfResClass = "io.github.patrikstar.plaza.core.designsystem.resources"
    publicResClass = false

    // Fonts are copied from design/fonts by the generator — one source of truth for Android, iOS-Compose and SwiftUI.
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = tasks.named<GenerateDesignTokensTask>("generateDesignTokens")
            .flatMap { it.composeResourcesOutputDirectory },
    )
}
