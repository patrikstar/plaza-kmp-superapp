import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * `plaza.kmp.compose` — a KMP library with Compose Multiplatform UI (shared by Android and the iOS-Compose app).
 *
 * Never apply this to presentation modules: ViewModels and UiState must stay free of Compose (ADR-003).
 */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.pluginId("plaza-kmp-library"))
            pluginManager.apply(libs.pluginId("compose-multiplatform"))
            pluginManager.apply(libs.pluginId("compose-compiler"))

            extensions.configure<KotlinMultiplatformExtension> {
                // Compose Multiplatform resources (fonts, strings) are packaged as Android resources/assets,
                // which the AGP KMP library plugin disables by default.
                targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                    androidResources.enable = true
                }

                sourceSets.named("commonMain") {
                    dependencies {
                        listOf(
                            "compose-runtime",
                            "compose-foundation",
                            "compose-ui",
                            "compose-material3",
                            "compose-components-resources",
                            "compose-uiToolingPreview",
                        ).forEach { implementation(libs.findLibrary(it).get()) }
                    }
                }
            }
        }
    }
}
