package io.github.patrikstar.plaza.buildlogic.screens

import io.github.patrikstar.plaza.screengenerator.ScreenGenerator
import io.github.patrikstar.plaza.screengenerator.ScreenSpec
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Creates the files of a new screen on Android, iOS-Compose and iOS-SwiftUI and prints the registrations to paste.
 * Never edits an existing file and fails before writing anything if one of the target files exists.
 */
@DisableCachingByDefault(because = "Writes new source files into the repository")
abstract class NewScreenTask : DefaultTask() {

    @get:Input
    @get:Optional
    abstract val feature: Property<String>

    @get:Input
    @get:Optional
    abstract val screenName: Property<String>

    @get:Input
    @get:Optional
    abstract val screenArgs: Property<String>

    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    init {
        group = "plaza"
        description = "Creates a screen on all clients: -Pfeature=split -Pname=AddExpense [-Pargs=groupId:String]"
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun generate() {
        val spec = try {
            ScreenSpec.parse(
                feature = feature.orNull ?: throw GradleException("Missing -Pfeature=<feature>, e.g. -Pfeature=split"),
                name = screenName.orNull ?: throw GradleException("Missing -Pname=<ScreenName>, e.g. -Pname=AddExpense"),
                args = screenArgs.orNull,
            )
        } catch (e: IllegalArgumentException) {
            throw GradleException(e.message ?: "Invalid screen spec", e)
        }

        val root = repositoryRoot.get().asFile
        listOf("presentation", "ui").forEach { layer ->
            if (!root.resolve("feature/${spec.feature}/$layer").isDirectory) {
                throw GradleException("feature/${spec.feature}/$layer does not exist: create the feature modules first")
            }
        }

        val files = ScreenGenerator.files(spec)
        val existing = files.map { root.resolve(it.path) }.filter { it.exists() }
        if (existing.isNotEmpty()) {
            throw GradleException("Nothing generated, these files already exist:\n" + existing.joinToString("\n"))
        }

        files.forEach { file ->
            val target = root.resolve(file.path)
            target.parentFile.mkdirs()
            target.writeText(file.content)
            logger.lifecycle("created ${file.path}")
        }
        logger.lifecycle("")
        logger.lifecycle(ScreenGenerator.pasteInstructions(spec))
    }
}
