package io.github.patrikstar.plaza.buildlogic.tokens

import io.github.patrikstar.plaza.designtokens.DesignTokensGenerator
import io.github.patrikstar.plaza.designtokens.model.DesignTokenException
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Generates Compose (Kotlin) and SwiftUI (Swift + Asset Catalog) color tokens from DTCG JSON,
 * failing the build on invalid tokens or insufficient WCAG contrast.
 *
 * Declared inputs/outputs make it incremental and cacheable: unchanged JSON -> task is UP-TO-DATE.
 */
@CacheableTask
abstract class GenerateDesignTokensTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tokensDirectory: DirectoryProperty

    /** Build directory; added to the design system's Kotlin sources (step 6.3). */
    @get:OutputDirectory
    abstract val kotlinOutputDirectory: DirectoryProperty

    /** Inside the Swift package; committed to git so Xcode works without running Gradle. */
    @get:OutputDirectory
    abstract val swiftOutputDirectory: DirectoryProperty

    init {
        group = "plaza"
        description = "Generates Compose and SwiftUI color tokens from design/tokens/*.json and checks WCAG contrast."
    }

    @TaskAction
    fun generate() {
        val result = try {
            DesignTokensGenerator.generate(tokensDirectory.get().asFile)
        } catch (e: DesignTokenException) {
            throw GradleException(e.message ?: "Invalid design tokens", e)
        }
        writeAll(kotlinOutputDirectory.get().asFile, result.kotlinFiles)
        writeAll(swiftOutputDirectory.get().asFile, result.swiftFiles)
        logger.lifecycle(
            "Design tokens: ${result.kotlinFiles.size} Kotlin + ${result.swiftFiles.size} Swift/asset files, " +
                "${result.contrastReport.size} contrast checks passed.",
        )
    }

    /** Replaces the directory content, so removed tokens don't leave stale files behind. */
    private fun writeAll(root: File, files: Map<String, String>) {
        root.deleteRecursively()
        files.forEach { (relativePath, content) ->
            File(root, relativePath).apply {
                parentFile.mkdirs()
                writeText(content)
            }
        }
    }
}
