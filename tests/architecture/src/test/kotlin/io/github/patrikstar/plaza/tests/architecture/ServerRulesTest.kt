package io.github.patrikstar.plaza.tests.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

/** The server and the apps share only the kernel and the API contracts (ADR-004, ADR-032). */
class ServerRulesTest {

    private val production = Konsist.scopeFromProduction()

    private fun isServer(name: String): Boolean = name.startsWith("$ROOT.server")

    @Test
    fun serverSeesOnlyKernelAndContracts() {
        production.files
            .filter { isServer(it.packagee?.name.orEmpty()) }
            .assertFalse { file ->
                file.importsProject {
                    !isServer(it) && !it.startsWith("$ROOT.shared.kernel") && !it.hasSegment("contract")
                }
            }
    }

    @Test
    fun appsNeverSeeTheServer() {
        production.files
            .filterNot { isServer(it.packagee?.name.orEmpty()) }
            .assertFalse { file -> file.importsProject(::isServer) }
    }
}
