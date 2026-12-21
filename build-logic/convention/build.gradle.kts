import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "io.github.patrikstar.plaza.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    // compileOnly: the real plugin versions come from the root build's classpath
    // (declared once in the root build.gradle.kts), not from here.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
    compileOnly(libs.koin.compilerGradlePlugin)

    // Token parsing/generation logic (pure Kotlin, unit-tested separately).
    implementation(project(":design-tokens"))
    // `newScreen` templates and rendering (pure Kotlin, unit-tested separately).
    implementation(project(":screen-generator"))
}

tasks {
    validatePlugins {
        enableStricterValidation = true
        failOnWarning = true
    }
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = libs.plugins.plaza.android.application.get().pluginId
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidCompose") {
            id = libs.plugins.plaza.android.compose.get().pluginId
            implementationClass = "AndroidApplicationComposeConventionPlugin"
        }
        register("designTokens") {
            id = libs.plugins.plaza.design.tokens.get().pluginId
            implementationClass = "DesignTokensConventionPlugin"
        }
        register("kmpLibrary") {
            id = libs.plugins.plaza.kmp.library.get().pluginId
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("screenGenerator") {
            id = libs.plugins.plaza.screen.generator.get().pluginId
            implementationClass = "ScreenGeneratorConventionPlugin"
        }
        register("kmpCompose") {
            id = libs.plugins.plaza.kmp.compose.get().pluginId
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("server") {
            id = libs.plugins.plaza.server.get().pluginId
            implementationClass = "ServerConventionPlugin"
        }
        register("ktlint") {
            id = libs.plugins.plaza.ktlint.get().pluginId
            implementationClass = "KtlintConventionPlugin"
        }
    }
}
