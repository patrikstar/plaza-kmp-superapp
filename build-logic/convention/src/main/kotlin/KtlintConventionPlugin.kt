import io.github.patrikstar.plaza.buildlogic.libs
import io.github.patrikstar.plaza.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/**
 * `plaza.ktlint` — Kotlin code style (ktlint). Applied by the module convention plugins, so every module is checked.
 * Rules come from `.editorconfig` (Android Studio style, 120 columns, Composable naming allowed).
 *
 * `./gradlew ktlintCheck` checks, `./gradlew ktlintFormat` fixes what can be fixed. Generated code is skipped.
 */
class KtlintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.pluginId("jlleitschuh-ktlint"))

            extensions.configure<KtlintExtension> {
                version.set(libs.findVersion("ktlintCli").get().requiredVersion)
                filter {
                    exclude { element -> element.file.path.contains("/build/") }
                }
            }
        }
    }
}
