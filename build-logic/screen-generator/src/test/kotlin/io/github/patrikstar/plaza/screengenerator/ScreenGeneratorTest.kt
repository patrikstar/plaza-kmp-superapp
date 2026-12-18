package io.github.patrikstar.plaza.screengenerator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScreenGeneratorTest {

    private val withArgs = ScreenSpec.parse("split", "AddExpense", "groupId:String, amount:Long")
    private val noArgs = ScreenSpec.parse("split", "Settings", null)

    @Test
    fun namesAreDerivedFromPascalCase() {
        assertEquals("addExpense", withArgs.camelName)
        assertEquals("add_expense", withArgs.snakeName)
        assertEquals("addexpense", withArgs.packageSegment)
        assertEquals("Add expense", withArgs.title)
        assertEquals("Split", withArgs.featurePascal)
    }

    @Test
    fun argsAreParsed() {
        assertEquals(listOf(ScreenArg("groupId", "String"), ScreenArg("amount", "Long")), withArgs.args)
        assertTrue(noArgs.args.isEmpty())
    }

    @Test
    fun invalidInputIsRejected() {
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("Split", "AddExpense", null) }
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("split", "addExpense", null) }
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("split", "AddExpenseScreen", null) }
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("split", "AddExpense", "groupId") }
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("split", "AddExpense", "groupId:GroupId") }
        assertFailsWith<IllegalArgumentException> { ScreenSpec.parse("split", "AddExpense", "id:String,id:Int") }
    }

    @Test
    fun createsOneFilePerLayerAndPlatform() {
        assertEquals(
            listOf(
                "feature/split/presentation/src/commonMain/kotlin/io/github/patrikstar/plaza/feature/split/presentation/addexpense/AddExpenseContract.kt",
                "feature/split/presentation/src/commonMain/kotlin/io/github/patrikstar/plaza/feature/split/presentation/addexpense/AddExpenseViewModel.kt",
                "feature/split/presentation/src/commonTest/kotlin/io/github/patrikstar/plaza/feature/split/presentation/addexpense/AddExpenseViewModelTest.kt",
                "feature/split/ui/src/commonMain/kotlin/io/github/patrikstar/plaza/feature/split/ui/addexpense/AddExpenseScreen.kt",
                "iosApp/Plaza/PlazaSwiftUI/AddExpense/AddExpenseView.swift",
            ),
            ScreenGenerator.files(withArgs).map { it.path },
        )
    }

    @Test
    fun everyPlaceholderIsRendered() {
        (ScreenGenerator.files(withArgs) + ScreenGenerator.files(noArgs)).forEach { file ->
            assertFalse("{{" in file.content, "Unrendered placeholder in ${file.path}")
        }
    }

    @Test
    fun argumentsReachViewModelRouteAndSwift() {
        val files = ScreenGenerator.files(withArgs).associate { it.path.substringAfterLast('/') to it.content }

        assertTrue("@InjectedParam private val groupId: String," in files.getValue("AddExpenseViewModel.kt"))
        assertTrue("@InjectedParam private val amount: Long," in files.getValue("AddExpenseViewModel.kt"))
        assertTrue("koinViewModel { parametersOf(groupId, amount) }" in files.getValue("AddExpenseScreen.kt"))
        assertTrue("SplitRoute.AddExpense(\"groupId-1\", 1L)" in files.getValue("AddExpenseViewModelTest.kt"))
        assertTrue("let amount: Int64" in files.getValue("AddExpenseView.swift"))
        assertTrue("ViewModels.shared.addExpense(store: \$0, groupId: groupId, amount: amount)" in files.getValue("AddExpenseView.swift"))
    }

    @Test
    fun screenWithoutArgsHasNoInjectedParams() {
        val files = ScreenGenerator.files(noArgs).associate { it.path.substringAfterLast('/') to it.content }

        assertFalse("InjectedParam" in files.getValue("SettingsViewModel.kt"))
        assertTrue("koinViewModel()," in files.getValue("SettingsScreen.kt"))
        assertTrue("ViewModels.shared.settings(store: \$0) }" in files.getValue("SettingsView.swift"))
    }

    @Test
    fun screenStartsLoadingAndLoadsThroughTheBlockingDialogHelper() {
        val files = ScreenGenerator.files(noArgs).associate { it.path.substringAfterLast('/') to it.content }

        assertTrue("val isLoading: Boolean = true," in files.getValue("SettingsContract.kt"))
        assertTrue(".observeScreenContent(" in files.getValue("SettingsViewModel.kt"))
        assertTrue("onAction = viewModel::onDialogAction" in files.getValue("SettingsScreen.kt"))
        assertTrue("SettingsUiState(isLoading: true)" in files.getValue("SettingsView.swift"))
        assertTrue("onAction: { model?.onDialogAction(\$0, \$1) }" in files.getValue("SettingsView.swift"))
    }

    @Test
    fun pasteInstructionsCoverEveryRegistration() {
        val text = ScreenGenerator.pasteInstructions(withArgs)

        listOf(
            "public data class AddExpense(val groupId: String, val amount: Long) : SplitRoute",
            "viewModel<AddExpenseViewModel>()",
            "entry<SplitRoute.AddExpense> { route -> AddExpenseRoute(groupId = route.groupId, amount = route.amount) }",
            "<string name=\"add_expense_title\">Add expense</string>",
            "get<AddExpenseViewModel> { parametersOf(groupId, amount) }",
            "store.getOrCreate(key = \"\${groupId}/\${amount}\")",
            "case .addExpense(let route):",
        ).forEach { expected -> assertTrue(expected in text, "Missing: $expected") }
        assertTrue("public data object Settings : SplitRoute" in ScreenGenerator.pasteInstructions(noArgs))
    }

    @Test
    fun missingPlaceholderValueFails() {
        assertFailsWith<IllegalArgumentException> { Templates.render("{{unknown}}", emptyMap()) }
    }
}
