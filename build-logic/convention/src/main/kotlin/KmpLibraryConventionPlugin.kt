import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import io.github.patrikstar.plaza.buildlogic.intVersion
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import io.github.patrikstar.plaza.buildlogic.quietKoinNotices
import io.github.patrikstar.plaza.buildlogic.uniqueJarNames
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/**
 * `plaza.kmp.library` — a Kotlin Multiplatform library for Android + iOS.
 *
 * - Android target via `com.android.kotlin.multiplatform.library` (AGP 9: the old `com.android.library`
 *   can't be combined with the KMP plugin in one module).
 * - iOS: device (arm64) + Apple Silicon simulator only — no `iosX64` (Intel Macs), fewer targets = faster builds.
 * - Explicit API mode: every public declaration states its visibility and type (library hygiene, smaller Swift surface).
 * - Namespace derived from the project path: `:core:designsystem` -> `io.github.patrikstar.plaza.core.designsystem`.
 * - `commonTest` runs on the JVM (Android host tests, no emulator) and on the iOS simulator; `kotlin.test` is added
 *   to every module, test-only libraries (coroutines-test, Turbine) are added where needed.
 * - Maven group derived from the parent path (`:feature:split:domain` -> `io.github.patrikstar.plaza.feature.split`).
 *   Kotlin/Native names each klib `group:name`; without a group, `:feature:split:domain` and a future
 *   `:feature:auth:domain` would both be "domain" and clash when linked into one iOS framework.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            group = "io.github.patrikstar.plaza" + (parent?.path?.takeIf { it != ":" }?.replace(':', '.') ?: "")

            pluginManager.apply(libs.pluginId("kotlin-multiplatform"))
            pluginManager.apply(libs.pluginId("android-kmp-library"))
            pluginManager.apply(libs.pluginId("plaza-ktlint"))
            quietKoinNotices()

            extensions.configure<KotlinMultiplatformExtension> {
                explicitApi()

                iosArm64()
                iosSimulatorArm64()

                // The `android { }` block of a module is this target (AGP KMP plugin has no project-level extension).
                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    namespace = "io.github.patrikstar.plaza" + path.replace(':', '.').replace("-", "")
                    compileSdk = libs.intVersion("android-compileSdk")
                    minSdk = libs.intVersion("android-minSdk")
                    // Without this the AGP KMP plugin creates no Android test compilation and commonTest
                    // only runs on iOS. Host tests = plain JVM unit tests (`:module:testAndroidHostTest`).
                    withHostTest {}
                }

                sourceSets.named("commonTest") {
                    dependencies {
                        implementation(kotlin("test"))
                    }
                }
            }

            uniqueJarNames()

            tasks.withType<KotlinJvmCompile>().configureEach {
                compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
                // A warning is a bug or a deprecation to act on now, not later. JVM/Android compilations only:
                // iOS isn't built on PRs while SwiftUI is deferred, so native warnings must not break main.
                compilerOptions.allWarningsAsErrors.set(true)
            }
        }
    }
}
