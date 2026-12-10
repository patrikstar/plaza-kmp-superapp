import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import io.github.patrikstar.plaza.buildlogic.intVersion
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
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
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.pluginId("kotlin-multiplatform"))
            pluginManager.apply(libs.pluginId("android-kmp-library"))

            extensions.configure<KotlinMultiplatformExtension> {
                explicitApi()

                iosArm64()
                iosSimulatorArm64()

                // The `android { }` block of a module is this target (AGP KMP plugin has no project-level extension).
                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    namespace = "io.github.patrikstar.plaza" + path.replace(':', '.').replace("-", "")
                    compileSdk = libs.intVersion("android-compileSdk")
                    minSdk = libs.intVersion("android-minSdk")
                }
            }

            tasks.withType<KotlinJvmCompile>().configureEach {
                compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
            }
        }
    }
}
