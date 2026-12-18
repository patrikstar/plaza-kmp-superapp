package io.github.patrikstar.plaza.screengenerator

/** A file to create, relative to the repository root. */
data class GeneratedFile(val path: String, val content: String)

/**
 * Renders the files of a new screen on all three clients (ADR-011, ADR-017) and the lines to paste into files that
 * already exist. It only ever creates files: registrations in shared files are printed, not patched (ADR-017).
 */
object ScreenGenerator {

    fun files(spec: ScreenSpec): List<GeneratedFile> {
        val values = values(spec)
        val presentation = "feature/${spec.feature}/presentation/src"
        val ui = "feature/${spec.feature}/ui/src/commonMain/kotlin/${spec.basePath}/ui/${spec.packageSegment}"
        val kotlinDir = "kotlin/${spec.basePath}/presentation/${spec.packageSegment}"
        return listOf(
            "$presentation/commonMain/$kotlinDir/${spec.name}Contract.kt" to "Contract.kt.tmpl",
            "$presentation/commonMain/$kotlinDir/${spec.name}ViewModel.kt" to "ViewModel.kt.tmpl",
            "$presentation/commonTest/$kotlinDir/${spec.name}ViewModelTest.kt" to "ViewModelTest.kt.tmpl",
            "$ui/${spec.name}Screen.kt" to "Screen.kt.tmpl",
            "iosApp/Plaza/PlazaSwiftUI/${spec.name}/${spec.name}View.swift" to "View.swift.tmpl",
        ).map { (path, template) -> GeneratedFile(path, Templates.render(Templates.load(template), values)) }
    }

    /** The registrations a developer pastes by hand, with the file each one goes into. */
    fun pasteInstructions(spec: ScreenSpec): String {
        val n = spec.name
        val f = spec.feature
        val fp = spec.featurePascal
        val pkg = spec.basePackage
        val routeDeclaration = if (spec.args.isEmpty()) {
            "public data object $n : ${fp}Route"
        } else {
            "public data class $n(${spec.args.joinToString { "val ${it.name}: ${it.type}" }}) : ${fp}Route"
        }
        val entry = if (spec.args.isEmpty()) {
            "entry<${fp}Route.$n> { ${n}Route() }"
        } else {
            "entry<${fp}Route.$n> { route -> ${n}Route(${spec.args.joinToString { "${it.name} = route.${it.name}" }}) }"
        }
        val factory = if (spec.args.isEmpty()) {
            "fun ${spec.camelName}(store: ScreenViewModelStore): ${n}ViewModel =\n" +
                "    store.getOrCreate { get<${n}ViewModel>() }"
        } else {
            "fun ${spec.camelName}(store: ScreenViewModelStore, ${spec.args.joinToString { "${it.name}: ${it.type}" }}): ${n}ViewModel =\n" +
                "    store.getOrCreate(key = \"${spec.args.joinToString("/") { "\${${it.name}}" }}\") " +
                "{ get<${n}ViewModel> { parametersOf(${spec.args.joinToString { it.name }}) } }"
        }
        val destination = if (spec.args.isEmpty()) {
            "case .${spec.camelName}:\n    ${n}View()"
        } else {
            "case .${spec.camelName}(let route):\n    ${n}View(${spec.args.joinToString { "${it.name}: route.${it.name}" }})"
        }
        val presentationDir = "feature/$f/presentation/src/commonMain/kotlin/${spec.basePath}/presentation"

        return buildString {
            appendLine("Created ${n} on Android, iOS-Compose and iOS-SwiftUI. Paste these registrations:")
            section(
                "1. Route — $presentationDir/navigation/${fp}Route.kt (inside ${fp}Route)",
                routeDeclaration,
            )
            section(
                "2. Koin — $presentationDir/di/${fp}PresentationModule.kt",
                "import $pkg.presentation.${spec.packageSegment}.${n}ViewModel\n\nviewModel<${n}ViewModel>()",
            )
            section(
                "3. Compose entry — feature/$f/ui/src/commonMain/kotlin/${spec.basePath}/ui/navigation/${fp}Entries.kt",
                "import $pkg.ui.${spec.packageSegment}.${n}Route\n\n$entry",
            )
            section(
                "4. Strings — feature/$f/ui/src/commonMain/composeResources/values/strings.xml",
                "<string name=\"${spec.snakeName}_title\">${spec.title}</string>\n" +
                    "<string name=\"${spec.snakeName}_loading\">Loading</string>\n" +
                    "<string name=\"${spec.snakeName}_placeholder\">Content goes here.</string>",
            )
            section(
                "5. Swift factory — umbrella/shared/src/iosMain/kotlin/io/github/patrikstar/plaza/umbrella/shared/ViewModels.kt (inside object ViewModels)",
                "import $pkg.presentation.${spec.packageSegment}.${n}ViewModel\n\n$factory",
            )
            section(
                "6. SwiftUI destination — iosApp/Plaza/PlazaSwiftUI/$fp/${fp}Destination.swift (inside the switch)",
                destination,
            )
            appendLine("Then: navigate with navigator.navigate(${fp}Route.$n${if (spec.args.isEmpty()) "" else "(…)"}) from a ViewModel,")
            appendLine("run ./gradlew :feature:$f:presentation:testAndroidHostTest and build both Xcode schemes.")
            append("New Swift files need no Xcode project edits: PlazaSwiftUI is a synchronized folder.")
        }
    }

    private fun StringBuilder.section(title: String, code: String) {
        appendLine()
        appendLine(title)
        code.lines().forEach { appendLine("    $it") }
    }

    private fun values(spec: ScreenSpec): Map<String, String> {
        val args = spec.args
        val routeInstance = if (args.isEmpty()) {
            "${spec.featurePascal}Route.${spec.name}"
        } else {
            "${spec.featurePascal}Route.${spec.name}(${args.joinToString { it.sampleKotlin }})"
        }
        return mapOf(
            "name" to spec.name,
            "camelName" to spec.camelName,
            "snakeName" to spec.snakeName,
            "title" to spec.title,
            "feature" to spec.feature,
            "featurePascal" to spec.featurePascal,
            "package" to spec.basePackage,
            "screenPackage" to spec.packageSegment,
            "routeInstance" to routeInstance,
            "viewModelArgs" to args.joinToString("") { "    @InjectedParam private val ${it.name}: ${it.type},\n" },
            "viewModelArgsImport" to if (args.isEmpty()) "" else "import org.koin.core.annotation.InjectedParam\n",
            "testArgs" to args.joinToString("") { "${it.sampleKotlin}, " },
            "routeArgs" to args.joinToString("") { "    ${it.name}: ${it.type},\n" },
            "koinParameters" to if (args.isEmpty()) "()" else " { parametersOf(${args.joinToString { it.name }}) }",
            "koinParametersImport" to if (args.isEmpty()) "" else "import org.koin.core.parameter.parametersOf\n",
            "swiftProperties" to args.joinToString("") { "    let ${it.name}: ${it.swiftType}\n" },
            "swiftFactoryArgs" to args.joinToString("") { ", ${it.name}: ${it.name}" },
        )
    }
}
