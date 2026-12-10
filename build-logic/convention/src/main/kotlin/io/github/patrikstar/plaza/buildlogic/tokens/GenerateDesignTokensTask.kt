package io.github.patrikstar.plaza.buildlogic.tokens

import io.github.patrikstar.plaza.designtokens.DesignTokensGenerator
import io.github.patrikstar.plaza.designtokens.emit.composeResourceName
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
 * Generates Compose (Kotlin) and SwiftUI (Swift + Asset Catalog) design tokens from DTCG JSON,
 * copies the bundled fonts to both platforms, and fails the build on invalid tokens or insufficient WCAG contrast.
 *
 * Declared inputs/outputs make it incremental and cacheable: unchanged JSON/fonts -> task is UP-TO-DATE.
 */
@CacheableTask
abstract class GenerateDesignTokensTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val tokensDirectory: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val fontsDirectory: DirectoryProperty

    /** Kotlin sources, added to the module's `commonMain`. */
    @get:OutputDirectory
    abstract val kotlinOutputDirectory: DirectoryProperty

    /** A Compose resources directory (`font/…`), registered as the module's `commonMain` resources. */
    @get:OutputDirectory
    abstract val composeResourcesOutputDirectory: DirectoryProperty

    /** Inside the Swift package; committed to git so Xcode works without running Gradle. */
    @get:OutputDirectory
    abstract val swiftOutputDirectory: DirectoryProperty

    init {
        group = "plaza"
        description = "Generates Compose and SwiftUI design tokens from design/tokens/*.json, copies fonts, checks WCAG contrast."
    }

    @TaskAction
    fun generate() {
        val result = try {
            DesignTokensGenerator.generate(tokensDirectory.get().asFile)
        } catch (e: DesignTokenException) {
            throw GradleException(e.message ?: "Invalid design tokens", e)
        }

        val kotlinRoot = kotlinOutputDirectory.get().asFile
        val resourcesRoot = composeResourcesOutputDirectory.get().asFile
        val swiftRoot = swiftOutputDirectory.get().asFile
        listOf(kotlinRoot, resourcesRoot, swiftRoot).forEach { it.deleteRecursively() }

        writeAll(kotlinRoot, result.kotlinFiles)
        writeAll(swiftRoot, result.swiftFiles)

        val fontsDir = fontsDirectory.get().asFile
        result.fontFaces.forEach { face ->
            val source = File(fontsDir, face.file)
            if (!source.isFile) throw GradleException("Font file '${face.file}' (from typography.json) not found in $fontsDir")
            source.copyTo(File(resourcesRoot, "font/${composeResourceName(face.file)}.${source.extension}"))
            source.copyTo(File(swiftRoot, "Fonts/${face.file}"))
        }

        logger.lifecycle(
            "Design tokens: ${result.kotlinFiles.size} Kotlin + ${result.swiftFiles.size} Swift/asset files, " +
                "${result.fontFaces.size} fonts, ${result.contrastReport.size} contrast checks passed.",
        )
    }

    private fun writeAll(root: File, files: Map<String, String>) {
        files.forEach { (relativePath, content) ->
            File(root, relativePath).apply {
                parentFile.mkdirs()
                writeText(content)
            }
        }
    }
}
