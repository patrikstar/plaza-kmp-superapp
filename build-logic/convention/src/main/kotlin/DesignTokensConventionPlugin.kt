import io.github.patrikstar.plaza.buildlogic.tokens.GenerateDesignTokensTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

/**
 * `plaza.design.tokens` — registers `generateDesignTokens`.
 *
 * Applied to the root project for now (step 6.2a); moves to `core/designsystem` in step 6.3,
 * where the Kotlin output becomes part of the module's sources.
 */
class DesignTokensConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val repoRoot = rootProject.layout.projectDirectory
            tasks.register<GenerateDesignTokensTask>("generateDesignTokens") {
                tokensDirectory.set(repoRoot.dir("design/tokens"))
                kotlinOutputDirectory.set(layout.buildDirectory.dir("generated/designTokens/kotlin"))
                swiftOutputDirectory.set(
                    repoRoot.dir("iosApp/Packages/PlazaDesignSystem/Sources/PlazaDesignSystem/Generated"),
                )
            }
        }
    }
}
