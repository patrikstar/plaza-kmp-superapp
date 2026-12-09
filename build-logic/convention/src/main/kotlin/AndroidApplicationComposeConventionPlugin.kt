import com.android.build.api.dsl.ApplicationExtension
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `plaza.android.compose` — adds Compose to an Android application module.
 *
 * Since Kotlin 2.0 the Compose compiler ships with Kotlin itself (`org.jetbrains.kotlin.plugin.compose`),
 * so its version always equals the Kotlin version — no separate compatibility matrix.
 */
class AndroidApplicationComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.pluginId("android-application"))
            pluginManager.apply(libs.pluginId("compose-compiler"))

            extensions.configure<ApplicationExtension> {
                buildFeatures {
                    compose = true
                }
            }
        }
    }
}
