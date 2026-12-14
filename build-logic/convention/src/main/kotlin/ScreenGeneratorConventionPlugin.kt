import io.github.patrikstar.plaza.buildlogic.screens.NewScreenTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

/**
 * `plaza.screen.generator` — registers `newScreen` on the root project (ADR-017):
 *
 *     ./gradlew newScreen -Pfeature=split -Pname=AddExpense -Pargs=groupId:String
 */
class ScreenGeneratorConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            tasks.register<NewScreenTask>("newScreen") {
                feature.set(providers.gradleProperty("feature"))
                screenName.set(providers.gradleProperty("name"))
                screenArgs.set(providers.gradleProperty("args"))
                repositoryRoot.set(layout.projectDirectory)
            }
        }
    }
}
