import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import io.github.patrikstar.plaza.buildlogic.quietKoinNotices
import io.github.patrikstar.plaza.buildlogic.uniqueJarNames
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.kotlin
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/**
 * `plaza.server` — a module of the Ktor server (`server/...`, ADR-032): plain Kotlin/JVM, the same code style and
 * warnings-as-errors as the client modules, `kotlin.test` on JUnit 5.
 */
class ServerConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            group = "io.github.patrikstar.plaza.server"

            pluginManager.apply(libs.pluginId("kotlin-jvm"))
            pluginManager.apply(libs.pluginId("plaza-ktlint"))
            quietKoinNotices()

            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            tasks.withType<KotlinJvmCompile>().configureEach {
                compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
                compilerOptions.allWarningsAsErrors.set(true)
            }

            uniqueJarNames()

            dependencies {
                add("testImplementation", kotlin("test"))
            }
            tasks.withType<Test>().configureEach {
                useJUnitPlatform()
            }
        }
    }
}
