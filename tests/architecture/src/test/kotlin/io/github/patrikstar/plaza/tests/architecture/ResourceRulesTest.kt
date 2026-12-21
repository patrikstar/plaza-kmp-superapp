package io.github.patrikstar.plaza.tests.architecture

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Rules for Compose Multiplatform resources, which differ from Android's own `res/`. */
class ResourceRulesTest {

    private val rootDir = File(requireNotNull(System.getProperty("plaza.rootDir")) { "plaza.rootDir is not set" })

    /**
     * Compose resources keep `\'` as is, so the backslash shows on screen: write `’` instead
     * (`can’t`, `today’s`).
     */
    @Test
    fun stringsHaveNoEscapedApostrophes() {
        val offenders = rootDir.walkTopDown()
            .onEnter { it.name != "build" && !it.name.startsWith(".") }
            .filter { it.isFile && it.extension == "xml" && it.parentFile.parentFile?.name == "composeResources" }
            .flatMap { file ->
                file.readLines().withIndex()
                    .filter { (_, line) -> "\\'" in line }
                    .map { (index, _) -> "${file.relativeTo(rootDir)}:${index + 1}" }
            }
            .toList()
        assertTrue(offenders.isEmpty(), "Escaped apostrophes (use ’):\n${offenders.joinToString("\n")}")
    }
}
