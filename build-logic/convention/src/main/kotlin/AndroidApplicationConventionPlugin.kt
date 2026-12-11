import com.android.build.api.dsl.ApplicationExtension
import io.github.patrikstar.plaza.buildlogic.PlazaJavaVersion
import io.github.patrikstar.plaza.buildlogic.intVersion
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * `plaza.android.application` — an Android application module.
 *
 * Modules only set what is unique to them (namespace, applicationId, version);
 * SDK levels and JVM settings live here, in one place.
 *
 * AGP 9 has built-in Kotlin: no `org.jetbrains.kotlin.android` plugin is applied,
 * and the Kotlin jvmTarget follows `compileOptions.targetCompatibility`.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.pluginId("android-application"))

            extensions.configure<ApplicationExtension> {
                compileSdk = libs.intVersion("android-compileSdk")
                defaultConfig {
                    minSdk = libs.intVersion("android-minSdk")
                    targetSdk = libs.intVersion("android-targetSdk")
                }
                compileOptions {
                    sourceCompatibility = PlazaJavaVersion
                    targetCompatibility = PlazaJavaVersion
                }
                buildTypes {
                    release {
                        // Shrinking/obfuscation is enabled together with signing and baseline profiles later.
                        isMinifyEnabled = false
                        // Until a real upload key exists (Play / secrets in CI), release builds are signed with the
                        // debug key, so CI release APKs install on any device (Firebase App Distribution testers).
                        signingConfig = signingConfigs.getByName("debug")
                    }
                }
            }
        }
    }
}
