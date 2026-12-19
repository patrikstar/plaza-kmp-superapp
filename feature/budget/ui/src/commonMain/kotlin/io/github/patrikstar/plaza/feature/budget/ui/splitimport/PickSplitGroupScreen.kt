package io.github.patrikstar.plaza.feature.budget.ui.splitimport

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
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.PickSplitGroupIntent
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.PickSplitGroupUiState
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.PickSplitGroupViewModel
import io.github.patrikstar.plaza.feature.budget.presentation.splitimport.SplitGroupItem
import io.github.patrikstar.plaza.feature.budget.ui.resources.Res
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_close
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_empty_body
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_empty_title
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_loading
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_open
import io.github.patrikstar.plaza.feature.budget.ui.resources.pick_group_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Rendered inside the shell's bottom sheet (ADR-018); a tap on a group picks it, so there's no confirm action. */
@Composable
public fun PickSplitGroupRoute(
    modifier: Modifier = Modifier,
    viewModel: PickSplitGroupViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    PickSplitGroupScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun PickSplitGroupScreen(
    state: PickSplitGroupUiState,
    onIntent: (PickSplitGroupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.pick_group_title),
            cancelText = stringResource(Res.string.pick_group_close),
            onCancel = { onIntent(PickSplitGroupIntent.CloseClicked) },
            confirmText = null,
        )
        val contentPadding = PaddingValues(
            start = PlazaSpacing.md,
            end = PlazaSpacing.md,
            top = PlazaSpacing.xs,
            bottom = PlazaSpacing.lg,
        )
        when {
            state.isLoading -> Box(Modifier.heightIn(min = 240.dp)) {
                LoadingPlaceholder(stringResource(Res.string.pick_group_loading), contentPadding) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
            state.hasNoGroups -> Box(Modifier.heightIn(min = 240.dp)) {
                StateMessage(
                    title = stringResource(Res.string.pick_group_empty_title),
                    body = stringResource(Res.string.pick_group_empty_body),
                    contentPadding = contentPadding,
                )
            }
            else -> LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                items(state.groups, key = { it.id }) { group ->
                    PlazaListRow(
                        title = group.name,
                        subtitle = group.currencyCode,
                        onClick = { onIntent(PickSplitGroupIntent.GroupClicked(group.id)) },
                        onClickLabel = stringResource(Res.string.pick_group_open),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun PickSplitGroupPreview() {
    PlazaTheme(darkTheme = true) {
        PickSplitGroupScreen(
            state = PickSplitGroupUiState(
                isLoading = false,
                groups = listOf(SplitGroupItem("1", "Weekend in Lviv", "UAH"), SplitGroupItem("2", "Berlin", "EUR")),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun PickSplitGroupEmptyPreview() {
    PlazaTheme(darkTheme = false) {
        PickSplitGroupScreen(state = PickSplitGroupUiState(isLoading = false), onIntent = {})
    }
}
