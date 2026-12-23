package io.github.patrikstar.plaza.tests.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import kotlin.test.Test

/**
 * The layer rules of ADR-003 / ADR-004 as tests: UI → presentation → domain → kernel; data → domain, kernel.
 * A feature's `api` (public models) may be used by any layer.
 * Presentation never sees data. Only production sources are checked (tests may use fakes from anywhere).
 */
class LayerRulesTest {

    private val production = Konsist.scopeFromProduction()

    @Test
    fun kernelDependsOnNothingElseInTheProject() {
        production.files.inLayer(".shared.kernel").assertFalse { file ->
            file.importsProject { !it.startsWith("$ROOT.shared.kernel") }
        }
    }

    /** `.api`: a feature's public surface (ADR-004), e.g. Settings' domain builds on its own `AppSettings`. */
    @Test
    fun domainDependsOnlyOnKernelCommonAndApi() {
        production.files.inLayer(".domain").assertFalse { file ->
            file.importsProject { import ->
                listOf(".shared.kernel", ".core.common", ".domain", ".api.").none { layer -> import.contains(layer) }
            } || file.imports.any { it.name.startsWith("androidx.") }
        }
    }

    @Test
    fun presentationNeverSeesDataOrUi() {
        production.files.inLayer(".presentation").assertFalse { file ->
            file.importsProject {
                it.hasSegment("data") || it.hasSegment("database") || it.contains(".ui.") ||
                    it.contains(".designsystem")
            }
        }
    }

    @Test
    fun presentationIsFreeOfCompose() {
        production.files.inLayer(".presentation").assertFalse { file ->
            file.imports.any { it.name.startsWith("androidx.compose.") || it.name.startsWith("org.jetbrains.compose.") }
        }
    }

    @Test
    fun dataNeverSeesPresentationOrUi() {
        production.files.inLayer(".data").assertFalse { file ->
            file.importsProject { it.contains(".presentation") || it.contains(".ui.") || it.contains(".designsystem") }
        }
    }

    @Test
    fun uiNeverSeesDataOrDomain() {
        production.files.inLayer(".ui").assertFalse { file ->
            file.importsProject { it.hasSegment("data") || it.hasSegment("database") || it.contains(".domain") }
        }
    }

    /** ADR-042: a window that doesn't know the app lock would show above it. */
    @Test
    fun windowsComeFromTheDesignSystem() {
        production.files
            .filterNot { it.packagee?.name.orEmpty().startsWith("$ROOT.core.designsystem") }
            .assertFalse { file -> file.imports.any { it.name in RAW_WINDOWS } }
    }

    /** A feature's `database` module (Room entities, DAO; ADR-026) is its data layer's storage, nothing else's. */
    @Test
    fun databaseDependsOnlyOnCoreDatabase() {
        production.files.inLayer(".database").assertFalse { file ->
            file.importsProject { !it.hasSegment("database") }
        }
    }

    @Test
    fun viewModelsLiveInPresentationAndExtendMviViewModel() {
        production.classes()
            .filter { it.name.endsWith("ViewModel") && it.name != "MviViewModel" }
            .assertTrue { viewModel ->
                viewModel.packagee?.name.orEmpty().contains(".presentation") &&
                    viewModel.hasParent { parent -> parent.name.substringBefore("<") == "MviViewModel" }
            }
    }
}

private val RAW_WINDOWS = setOf(
    "androidx.compose.material3.AlertDialog",
    "androidx.compose.material3.BasicAlertDialog",
    "androidx.compose.material3.DatePickerDialog",
    "androidx.compose.material3.DropdownMenu",
    "androidx.compose.material3.ModalBottomSheet",
    "androidx.compose.ui.window.Dialog",
    "androidx.compose.ui.window.Popup",
)

internal const val ROOT = "io.github.patrikstar.plaza"

/** Files whose package is in [layer], e.g. `.presentation` matches `…feature.split.presentation.groups`. */
internal fun List<KoFileDeclaration>.inLayer(layer: String): List<KoFileDeclaration> = filter { file ->
    val pkg = file.packagee?.name.orEmpty()
    pkg.startsWith(ROOT) && (pkg.contains("$layer.") || pkg.endsWith(layer))
}

/** True if the package or import [this] has [segment] as a whole part: `data` matches `….data.x`, not `….database`. */
internal fun String.hasSegment(segment: String): Boolean = split('.').contains(segment)

/** True if the file imports a project package matching [predicate] (third-party imports are ignored). */
internal fun KoFileDeclaration.importsProject(predicate: (String) -> Boolean): Boolean =
    imports.any { it.name.startsWith(ROOT) && predicate(it.name) }
