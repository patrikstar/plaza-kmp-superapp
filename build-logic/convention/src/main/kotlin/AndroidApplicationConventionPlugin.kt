import com.android.build.api.dsl.ApplicationExtension
import io.github.patrikstar.plaza.buildlogic.PlazaJavaVersion
import io.github.patrikstar.plaza.buildlogic.intVersion
import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import io.github.patrikstar.plaza.buildlogic.quietKoinNotices
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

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
            pluginManager.apply(libs.pluginId("plaza-ktlint"))
            quietKoinNotices()

            // A warning is a bug or a deprecation to act on now, not later (AGP 9 built-in Kotlin).
            tasks.withType<KotlinCompilationTask<*>>().configureEach {
                compilerOptions.allWarningsAsErrors.set(true)
            }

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
                // Android Lint for the app and every module it depends on (`./gradlew :app:android:lintDebug`).
                // Known issues live in lint-baseline.xml; new ones fail the build.
                lint {
                    checkDependencies = true
                    abortOnError = true
                    baseline = file("lint-baseline.xml")
                    // Dependency freshness is Renovate's job (docs/ci.md), not a lint failure.
                    disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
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
