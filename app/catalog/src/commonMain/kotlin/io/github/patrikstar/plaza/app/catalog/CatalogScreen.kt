package io.github.patrikstar.plaza.app.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.app.catalog.generated.resources.Res
import io.github.patrikstar.plaza.app.catalog.generated.resources.ic_catalog_tile
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadErrorMessage
import io.github.patrikstar.plaza.core.designsystem.component.MiniAppShortcut
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaChipRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCodeField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaDateField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaFilterChip
import io.github.patrikstar.plaza.core.designsystem.component.PlazaGroupedRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaMark
import io.github.patrikstar.plaza.core.designsystem.component.PlazaOptionRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPasswordField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSearchField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTab
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTabBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.PlazaValueRow
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SettingsButton
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.overlay.ChoiceDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.DialogChoice
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

/**
 * Design system showcase. Expects to be hosted inside `PlazaTheme { }` (Android Activity / iOS view controller).
 * Hard-coded strings on purpose: this is a developer screen, not product UI.
 */
@Composable
public fun CatalogScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PlazaTheme.colors.bgCanvas)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(PlazaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
    ) {
        Text("Plaza", style = PlazaTheme.typography.display, color = PlazaTheme.colors.textPrimary)

        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Total balance", style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            AmountText(
                formattedAmount = "₴ 12 480,50",
                direction = AmountDirection.Neutral,
                accessibilityLabel = "Total balance 12480 hryvnias 50 kopiyok",
                size = AmountSize.Hero,
            )
        }

        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Weekend in Lviv", style = PlazaTheme.typography.title)
            ExpenseRow("Olena owes you", "+₴ 350,00", AmountDirection.Positive, "Olena owes you 350 hryvnias")
            ExpenseRow("You owe Taras", "−₴ 120,00", AmountDirection.Negative, "You owe Taras 120 hryvnias")
            ExpenseRow(
                "Dinner, split equally",
                "₴ 1 111,11",
                AmountDirection.Neutral,
                "Dinner 1111 hryvnias 11 kopiyok",
            )
        }

        PlazaButton(text = "Add expense", onClick = {}, modifier = Modifier.fillMaxWidth())
        PlazaButton(
            text = "Settle up",
            onClick = {},
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )

        PlazaMark()
        SettingsButton(onClick = {})

        SectionHeader("Text fields")
        PlazaDateField(epochDay = null, text = "", label = "Date of birth", onSelect = {})
        PlazaTextField(value = "Taxi", onValueChange = {}, label = "Title")
        PlazaTextField(
            value = "-5",
            onValueChange = {},
            label = "Amount",
            suffix = "UAH",
            errorText = "Must be greater than zero",
        )
        PlazaPasswordField(value = "plaza-demo", onValueChange = {}, label = "Password")
        PlazaSearchField(value = "", onValueChange = {}, placeholder = "Name or purpose", focusOnOpen = false)
        PlazaSearchField(value = "Café", onValueChange = {}, placeholder = "Name or purpose", focusOnOpen = false)
        PlazaCodeField(value = "1234", length = 6, onValueChange = {}, accessibilityLabel = "One-time code")
        PlazaCodeField(
            value = "000000",
            length = 6,
            onValueChange = {},
            accessibilityLabel = "One-time code",
            errorText = "Wrong code",
        )

        SectionHeader("List rows")
        PlazaListRow(title = "Weekend in Lviv", subtitle = "4 members", onClick = {}, onClickLabel = "Open group") {
            LabeledAmount(label = "You are owed", formattedAmount = "+₴ 230,00", direction = AmountDirection.Positive)
        }
        PlazaListRow(title = "Flat on Khreshchatyk", subtitle = "3 members") {
            LabeledAmount(label = "You owe", formattedAmount = "−₴ 1 450,00", direction = AmountDirection.Negative)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar("Olena")
            Spacer(Modifier.width(PlazaSpacing.sm))
            Text("Olena", style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
        }

        PlazaRowGroup(listOf("₴" to "Regular account", "€" to "Currency account")) { (symbol, name) ->
            PlazaGroupedRow(
                title = name,
                subtitle = "1 card",
                onClick = {},
                onClickLabel = "Open account",
                contentDescription = name,
                leading = { TintTile(symbol, PlazaTint.of(name)) },
            )
        }

        SectionHeader("Tints and chips")
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
            PlazaTint.entries.forEach { TintTile(symbol = it.name.take(1), tint = it) }
        }
        PlazaChipRow {
            PlazaFilterChip("All", selected = true, onClick = {})
            PlazaFilterChip("Money in", selected = false, onClick = {})
        }

        SectionHeader("Options")
        Column(Modifier.selectableGroup()) {
            PlazaOptionRow("English", selected = true, onClick = {})
            PlazaOptionRow("Ukrainian", selected = false, onClick = {})
        }

        SectionHeader("Mini-app shortcuts")
        Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
            val icon = painterResource(Res.drawable.ic_catalog_tile)
            MiniAppShortcut(title = "Split", icon = icon, tint = PlazaTint.Coral, onClick = {})
            MiniAppShortcut(title = "Budget", icon = icon, tint = PlazaTint.Amber, onClick = {})
        }

        SectionHeader("Tab bar")
        val tabIcon = painterResource(Res.drawable.ic_catalog_tile)
        PlazaTabBar(
            listOf(
                PlazaTab("Home", tabIcon, isSelected = true, badge = 0, onClick = {}),
                PlazaTab("Chat", tabIcon, isSelected = false, badge = 3, onClick = {}),
            ),
        )

        SectionHeader("Value rows")
        PlazaRowGroup(listOf("Language" to "English", "Name" to "Olena Koval")) { (label, value) ->
            val isLocked = label == "Name"
            PlazaValueRow(label, value, onClick = if (isLocked) null else ({}), isLocked = isLocked)
        }

        SectionHeader("Labeled text and caption")
        PlazaLabeledText("Recipient", "Olena Koval")
        PlazaCaption("The money arrives today.")

        SectionHeader("Photo (not loaded yet)")
        PlazaPhoto(url = "", contentDescription = null, modifier = Modifier.size(96.dp))

        SectionHeader("Loading skeleton")
        SkeletonCard(listOf(DpSize(80.dp, 12.dp), DpSize(180.dp, 36.dp)))
        SkeletonCard(SkeletonRowLines)

        SectionHeader("State message")
        PlazaCard(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            StateMessage(
                title = "No groups yet",
                body = "Create a group to start splitting expenses with friends.",
                contentPadding = PaddingValues(0.dp),
                icon = painterResource(Res.drawable.ic_catalog_tile),
            )
        }
        SectionMessage(title = "No expenses yet", body = "Add the first one: who paid, and how to split it.")

        SectionHeader("Load error (part of a list)")
        LoadErrorMessage("Couldn't load the listings", onRetry = {})

        SectionHeader("Content error (root screen)")
        PlazaCard(modifier = Modifier.fillMaxWidth().height(220.dp)) {
            ContentErrorMessage(
                error = ContentError(ClientErrorCodes.NO_CONNECTION),
                onRetry = {},
                contentPadding = PaddingValues(0.dp),
            )
        }

        SectionHeader("Sheet header")
        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            PlazaSheetHeader(
                title = "Add expense",
                onCancel = {},
                confirmText = "Save",
                onConfirm = {},
            )
            PlazaSheetHeader(
                title = "Add expense",
                onCancel = {},
                confirmText = "Save",
                onConfirm = {},
                confirmEnabled = false,
            )
        }

        SectionHeader("Overlays")
        OverlaysDemo()
    }
}

/** Buttons that open the shared overlay layer the way a ViewModel would. */
@Composable
private fun OverlaysDemo() {
    var overlays by remember { mutableStateOf(ScreenOverlays.None) }
    LaunchedEffect(overlays.isLoading) {
        if (overlays.isLoading) {
            delay(1_500)
            overlays = overlays.copy(loadingCount = 0)
        }
    }
    PlazaButton(
        text = "Show loading",
        onClick = { overlays = overlays.copy(loadingCount = 1) },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    PlazaButton(
        text = "Show error",
        onClick = { overlays = overlays.copy(dialogs = listOf(ScreenDialog.GeneralError)) },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    PlazaButton(
        text = "Show no internet",
        onClick = { overlays = overlays.copy(dialogs = listOf(ScreenDialog.NoInternet)) },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    PlazaButton(
        text = "Show load failed",
        onClick = {
            val dialog = ScreenDialog.LoadFailed(ClientErrorCodes.NO_CONNECTION, canGoBack = true)
            overlays = overlays.copy(dialogs = listOf(dialog))
        },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    PlazaButton(
        text = "Show not found",
        onClick = { overlays = overlays.copy(dialogs = listOf(ScreenDialog.NotFound)) },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    var isConfirmOpen by remember { mutableStateOf(false) }
    PlazaButton(
        text = "Show confirm",
        onClick = { isConfirmOpen = true },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    if (isConfirmOpen) {
        ConfirmDialog(
            title = "Delete expense?",
            body = "Balances will be recalculated.",
            confirmText = "Delete",
            onConfirm = { isConfirmOpen = false },
            onDismiss = { isConfirmOpen = false },
            isDestructive = true,
        )
    }
    var isChoiceOpen by remember { mutableStateOf(false) }
    PlazaButton(
        text = "Show choice",
        onClick = { isChoiceOpen = true },
        style = PlazaButtonStyle.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
    if (isChoiceOpen) {
        ChoiceDialog(
            title = "Remove Olena?",
            body = "What happens to her shares of expenses?",
            choices = listOf(
                DialogChoice("Split among the others", onClick = { isChoiceOpen = false }),
                DialogChoice("Keep her shares", onClick = { isChoiceOpen = false }),
            ),
            onDismiss = { isChoiceOpen = false },
        )
    }
    val close = { dialog: ScreenDialog -> overlays = overlays.copy(dialogs = overlays.dialogs - dialog) }
    // Blocking dialogs: any action just closes them here (a ViewModel would retry or leave the screen).
    ScreenOverlays(overlays, onDismiss = close, onAction = { dialog, _ -> close(dialog) })
}

@Composable
private fun ExpenseRow(title: String, amount: String, direction: AmountDirection, a11y: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textSecondary)
        AmountText(formattedAmount = amount, direction = direction, accessibilityLabel = a11y)
    }
}

@Preview
@Composable
private fun CatalogScreenPreview() {
    PlazaTheme(darkTheme = true) { CatalogScreen() }
}
