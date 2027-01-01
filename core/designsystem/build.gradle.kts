import io.github.patrikstar.plaza.buildlogic.tokens.GenerateDesignTokensTask

plugins {
    alias(libs.plugins.plaza.kmp.compose)
    // Generates PlazaColors/Typography/Dimens/Motion/Fonts into commonMain from design/tokens (ADR-010).
    alias(libs.plugins.plaza.design.tokens)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // ScreenOverlays renders the presentation overlay state (ADR-017). A future core:ui would take this over.
            implementation(projects.core.presentation)
            // ObserveEffects: repeatOnLifecycle + LocalLifecycleOwner.
            implementation(libs.androidx.lifecycle.runtimeCompose)
            // PlazaPhoto. How pictures are loaded is up to the app (`core:images`).
            implementation(libs.coil.composeUi)
            // QrCode.
            implementation(libs.qrose)
            // SavePasswordEffect: whether the screen is leaving.
            implementation(libs.androidx.navigation3.ui)
        }
    }
}

// Compose resources accept one directory per source set: the generated fonts and the hand-written strings and
// drawables (src/commonMain/composeResources) are merged into one directory first.
val mergeComposeResources = tasks.register<Sync>("mergeDesignSystemComposeResources") {
    from(tasks.named<GenerateDesignTokensTask>("generateDesignTokens").flatMap { it.composeResourcesOutputDirectory })
    from(layout.projectDirectory.dir("src/commonMain/composeResources"))
    into(layout.buildDirectory.dir("generated/designSystemComposeResources"))
}

compose.resources {
    // Must match DesignTokensGenerator.RESOURCES_PACKAGE (generated PlazaFonts.kt imports Res from here).
    packageOfResClass = "io.github.patrikstar.plaza.core.designsystem.resources"
    publicResClass = false

    // Fonts are copied from design/fonts by the generator — one source of truth for Android, iOS-Compose and SwiftUI.
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = layout.dir(mergeComposeResources.map { it.destinationDir }),
    )
}
