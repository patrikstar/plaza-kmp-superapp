package io.github.patrikstar.plaza.feature.split.ui.choosegroup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.SectionMessage
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupIntent
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupItem
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupUiState
import io.github.patrikstar.plaza.feature.split.presentation.choosegroup.ChooseGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.choose_group_action
import io.github.patrikstar.plaza.feature.split.ui.resources.choose_group_empty_body
import io.github.patrikstar.plaza.feature.split.ui.resources.choose_group_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_create
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_members
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Rendered inside the shell's bottom sheet (ADR-018); a tap on a group picks it, so there's no confirm action. */
@Composable
public fun ChooseGroupRoute(
    route: SplitRoute.ChooseGroup,
    modifier: Modifier = Modifier,
    viewModel: ChooseGroupViewModel = koinViewModel(key = route.toString()) { parametersOf(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ChooseGroupScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ChooseGroupScreen(
    state: ChooseGroupUiState,
    onIntent: (ChooseGroupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.choose_group_title),
            onCancel = { onIntent(ChooseGroupIntent.CloseClicked) },
            confirmText = null,
        )
        val contentPadding = PaddingValues(
            start = PlazaSpacing.md,
            end = PlazaSpacing.md,
            top = PlazaSpacing.xs,
            bottom = PlazaSpacing.lg,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 240.dp)) {
                LoadingPlaceholder(stringResource(Res.string.groups_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            Groups(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun Groups(
    state: ChooseGroupUiState,
    onIntent: (ChooseGroupIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        item(key = "payment") { PlazaLabeledText(state.paymentTitle, state.paymentAmount) }
        if (state.hasNoGroups) {
            item(key = "empty") {
                SectionMessage(
                    stringResource(Res.string.groups_empty_title),
                    stringResource(Res.string.choose_group_empty_body),
                )
            }
        }
        items(state.groups, key = { it.id }) { group ->
            PlazaListRow(
                title = group.name,
                subtitle = pluralStringResource(Res.plurals.groups_members, group.memberCount, group.memberCount),
                onClick = { onIntent(ChooseGroupIntent.GroupClicked(group.id)) },
                onClickLabel = stringResource(Res.string.choose_group_action),
                leading = { TintTile(group.name) },
            )
        }
        item(key = "create") {
            PlazaButton(
                text = stringResource(Res.string.groups_create),
                onClick = { onIntent(ChooseGroupIntent.CreateGroupClicked) },
                modifier = Modifier.fillMaxWidth(),
                style = PlazaButtonStyle.Secondary,
            )
        }
    }
}

private val previewState = ChooseGroupUiState(
    isLoading = false,
    paymentTitle = "Corner Bistro",
    paymentAmount = "€ 32,50",
    groups = listOf(ChooseGroupItem("1", "Weekend in Lviv", 4), ChooseGroupItem("2", "KotlinConf Berlin", 2)),
)

@Preview
@Composable
private fun ChooseGroupDarkPreview() {
    PlazaTheme(darkTheme = true) { ChooseGroupScreen(state = previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ChooseGroupEmptyLightPreview() {
    PlazaTheme(darkTheme = false) {
        ChooseGroupScreen(state = previewState.copy(groups = emptyList()), onIntent = {})
    }
}
