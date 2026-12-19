package io.github.patrikstar.plaza.tests.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

/**
 * Only assemblers know implementations (ADR-004, ADR-007): they start Koin and are the only ones outside a feature
 * that may see its `data` module. Assemblers: the Android app (root package and `di`), `app.graph`, `umbrella`.
 */
class AssemblerRulesTest {

    private val production = Konsist.scopeFromProduction()

    private val assemblerPackages = listOf("$ROOT.di", "$ROOT.app.graph", "$ROOT.umbrella")

    private fun isAssembler(pkg: String): Boolean = pkg == ROOT || assemblerPackages.any { pkg.startsWith(it) }

    @Test
    fun onlyAssemblersStartKoin() {
        production.files
            .filter { file -> file.imports.any { it.name == "org.koin.core.context.startKoin" } }
            .assertFalse { file -> !isAssembler(file.packagee?.name.orEmpty()) }
    }

    @Test
    fun onlyAssemblersAndTheFeatureItselfSeeData() {
        production.files
            .filterNot { file ->
                val pkg = file.packagee?.name.orEmpty()
                isAssembler(pkg) || pkg.hasSegment("data")
            }
            .assertFalse { file -> file.importsProject { it.hasSegment("data") } }
    }

    /** Room types stay behind a feature's repository (ADR-026): only its `data` and the assemblers open databases. */
    @Test
    fun onlyAssemblersAndDataSeeDatabases() {
        production.files
            .filterNot { file ->
                val pkg = file.packagee?.name.orEmpty()
                isAssembler(pkg) || pkg.hasSegment("data") || pkg.hasSegment("database")
            }
            .assertFalse { file -> file.importsProject { it.hasSegment("database") } }
    }
}
