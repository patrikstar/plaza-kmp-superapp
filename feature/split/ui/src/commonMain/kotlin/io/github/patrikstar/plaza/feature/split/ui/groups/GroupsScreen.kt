package io.github.patrikstar.plaza.feature.split.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupItem
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsIntent
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsUiState
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_body
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_members
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_open_action
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_are_owed
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_owe
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Stateful entry: gets the ViewModel from Koin (scoped to this screen's back stack entry — see `PlazaApp`),
 * collects state and delegates rendering to [GroupsScreen].
 * No effects to observe: opening a group is navigation (Navigator), not an effect (ADR-005).
 */
@Composable
public fun GroupsRoute(
    modifier: Modifier = Modifier,
    viewModel: GroupsViewModel = koinViewModel(),
) {
    // collectAsStateWithLifecycle stops collecting below STARTED (app in background) — no wasted work.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    GroupsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        contentError = overlays.contentError,
        onRetry = viewModel::onContentRetry,
        modifier = modifier,
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

/** Stateless rendering: state in, intents out. Previews and UI tests use this directly. */
@Composable
internal fun GroupsScreen(
    state: GroupsUiState,
    onIntent: (GroupsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentError: ContentError? = null,
    onRetry: () -> Unit = {},
) {
    PlazaScreenScaffold(title = stringResource(Res.string.groups_title), modifier = modifier) { contentPadding ->
        when {
            // The root screen: a failed load is shown inline, so system Back still leaves the app (ADR-017).
            contentError != null -> ContentErrorMessage(contentError, onRetry, contentPadding)
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.groups_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty -> StateMessage(
                title = stringResource(Res.string.groups_empty_title),
                body = stringResource(Res.string.groups_empty_body),
                contentPadding = contentPadding,
            )
            else -> GroupsList(state.groups, onIntent, contentPadding)
        }
    }
}

@Composable
private fun GroupsList(groups: List<GroupItem>, onIntent: (GroupsIntent) -> Unit, contentPadding: PaddingValues) {
    val openGroup = stringResource(Res.string.groups_open_action)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        // Stable keys: rows keep their state and animate correctly when the list changes.
        items(groups, key = { it.id }) { group ->
            PlazaListRow(
                title = group.name,
                subtitle = pluralStringResource(Res.plurals.groups_members, group.memberCount, group.memberCount),
                onClick = { onIntent(GroupsIntent.GroupClicked(group.id)) },
                onClickLabel = openGroup,
            ) {
                BalanceLabel(group.balance)
            }
        }
    }
}

@Composable
private fun BalanceLabel(balance: BalanceUi) {
    when (balance) {
        is BalanceUi.YouAreOwed -> LabeledAmount(
            label = stringResource(Res.string.groups_you_are_owed),
            formattedAmount = balance.amount,
            direction = AmountDirection.Positive,
        )
        is BalanceUi.YouOwe -> LabeledAmount(
            label = stringResource(Res.string.groups_you_owe),
            formattedAmount = balance.amount,
            direction = AmountDirection.Negative,
        )
        BalanceUi.Settled -> Text(
            text = stringResource(Res.string.groups_settled),
            style = PlazaTheme.typography.label,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

// --- Previews (stateless screen with hand-made state; no Koin, no ViewModel) ---

private val previewGroups = listOf(
    GroupItem("lviv", "Weekend in Lviv", 4, BalanceUi.YouAreOwed("+₴ 230,00")),
    GroupItem("flat", "Flat on Khreshchatyk", 3, BalanceUi.YouOwe("−₴ 1 450,00")),
    GroupItem("bukovel", "Ski trip to Bukovel", 6, BalanceUi.Settled),
    GroupItem("berlin", "KotlinConf Berlin", 1, BalanceUi.YouAreOwed("+€ 42,50")),
)

@Composable
private fun PreviewScreen(state: GroupsUiState, dark: Boolean) {
    PlazaTheme(darkTheme = dark) {
        GroupsScreen(state = state, onIntent = {})
    }
}

@Preview
@Composable
private fun GroupsContentDarkPreview() {
    PreviewScreen(GroupsUiState(isLoading = false, groups = previewGroups), dark = true)
}

@Preview
@Composable
private fun GroupsContentLightPreview() {
    PreviewScreen(GroupsUiState(isLoading = false, groups = previewGroups), dark = false)
}

@Preview
@Composable
private fun GroupsLoadingPreview() {
    PreviewScreen(GroupsUiState(isLoading = true), dark = true)
}

@Preview
@Composable
private fun GroupsEmptyPreview() {
    PreviewScreen(GroupsUiState(isLoading = false, groups = emptyList()), dark = false)
}

@Preview
@Composable
private fun GroupsLoadFailedPreview() {
    PlazaTheme(darkTheme = false) {
        GroupsScreen(
            state = GroupsUiState(isLoading = true),
            onIntent = {},
            contentError = ContentError(ClientErrorCodes.NO_CONNECTION),
        )
    }
}
