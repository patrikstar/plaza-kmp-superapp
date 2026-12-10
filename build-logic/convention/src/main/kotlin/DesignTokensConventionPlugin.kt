import io.github.patrikstar.plaza.buildlogic.tokens.GenerateDesignTokensTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * `plaza.design.tokens` — registers `generateDesignTokens` and, in a KMP module, adds the generated
 * Kotlin to `commonMain`. Applied to `core/designsystem` only.
 *
 * The generated fonts directory is exposed as [GenerateDesignTokensTask.composeResourcesOutputDirectory];
 * the module registers it with `compose.resources.customDirectory(...)`.
 */
class DesignTokensConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val repoRoot = rootProject.layout.projectDirectory
            val generate = tasks.register<GenerateDesignTokensTask>("generateDesignTokens") {
                tokensDirectory.set(repoRoot.dir("design/tokens"))
                fontsDirectory.set(repoRoot.dir("design/fonts"))
                kotlinOutputDirectory.set(layout.buildDirectory.dir("generated/designTokens/kotlin"))
                composeResourcesOutputDirectory.set(layout.buildDirectory.dir("generated/designTokens/composeResources"))
                swiftOutputDirectory.set(
                    repoRoot.dir("iosApp/Packages/PlazaDesignSystem/Sources/PlazaDesignSystem/Generated"),
                )
            }

            pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
                extensions.configure<KotlinMultiplatformExtension> {
                    sourceSets.named("commonMain") {
                        // A provider mapped from the task output carries the task dependency:
                        // compiling commonMain runs the generator first.
                        kotlin.srcDir(generate.flatMap { it.kotlinOutputDirectory })
                    }
                }
            }
        }
    }
}
