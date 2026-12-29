package io.github.patrikstar.plaza.feature.split.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.LabeledAmount
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupItem
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsIntent
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsUiState
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.presentation.groups.InvitationItem
import io.github.patrikstar.plaza.feature.split.presentation.groups.LostChangesUi
import io.github.patrikstar.plaza.feature.split.ui.LostChangesCard
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_create
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_body
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_members
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_open_action
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_scan
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_are_owed
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_owe
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_split
import io.github.patrikstar.plaza.feature.split.ui.resources.invitation_accept
import io.github.patrikstar.plaza.feature.split.ui.resources.invitation_body
import io.github.patrikstar.plaza.feature.split.ui.resources.invitation_decline
import io.github.patrikstar.plaza.feature.split.ui.withSendingState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun GroupsRoute(
    modifier: Modifier = Modifier,
    viewModel: GroupsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    GroupsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        contentError = overlays.contentError,
        onRetry = viewModel::onContentRetry,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = !state.isLoading),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun GroupsScreen(
    state: GroupsUiState,
    onIntent: (GroupsIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentError: ContentError? = null,
    onRetry: () -> Unit = {},
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.groups_title),
        modifier = modifier,
        refresh = refresh,
        onBack = { onIntent(GroupsIntent.BackClicked) },
        actionBar = if (!state.isLoading) {
            {
                PlazaButton(
                    text = stringResource(Res.string.groups_scan),
                    onClick = { onIntent(GroupsIntent.ScanCodeClicked) },
                    modifier = Modifier.weight(1f),
                    style = PlazaButtonStyle.Secondary,
                )
                PlazaButton(
                    text = stringResource(Res.string.groups_create),
                    onClick = { onIntent(GroupsIntent.CreateGroupClicked) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        when {
            // The root screen: a failed load is shown inline, so system Back still leaves the app (ADR-017).
            contentError != null -> ContentErrorMessage(contentError, onRetry, contentPadding)
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.groups_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty && state.lostChanges == null -> StateMessage(
                title = stringResource(Res.string.groups_empty_title),
                body = stringResource(Res.string.groups_empty_body),
                contentPadding = contentPadding,
                modifier = Modifier.fillScrollable(),
                icon = painterResource(Res.drawable.ic_split),
            )
            else -> GroupsList(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun GroupsList(state: GroupsUiState, onIntent: (GroupsIntent) -> Unit, contentPadding: PaddingValues) {
    val openGroup = stringResource(Res.string.groups_open_action)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        state.lostChanges?.let { lost ->
            item(key = "lost-changes") {
                LostChangesCard(lost.groupName, lost.isGroupGone, onSeen = { onIntent(GroupsIntent.LostChangesSeen) })
            }
        }
        items(state.invitations, key = { "invitation-${it.id}" }) { InvitationCard(it, onIntent) }
        if (state.owedToMe.isNotEmpty() || state.owedByMe.isNotEmpty()) {
            item(key = "totals") { Totals(state.owedToMe, state.owedByMe) }
        }
        items(state.groups, key = { it.id }) { group ->
            PlazaListRow(
                title = group.name,
                subtitle = withSendingState(
                    pluralStringResource(Res.plurals.groups_members, group.memberCount, group.memberCount),
                    group.isUnsent,
                ),
                onClick = { onIntent(GroupsIntent.GroupClicked(group.id)) },
                onClickLabel = openGroup,
                leading = { TintTile(group.name) },
            ) {
                BalanceLabel(group.balance)
            }
        }
    }
}

@Composable
private fun InvitationCard(invitation: InvitationItem, onIntent: (GroupsIntent) -> Unit) {
    PlazaCard(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.invitation_body, invitation.invitedBy),
            style = PlazaTheme.typography.label,
            color = PlazaTheme.colors.textSecondary,
        )
        Text(
            text = invitation.groupName,
            style = PlazaTheme.typography.headline,
            modifier = Modifier.padding(top = PlazaSpacing.xxs),
        )
        Text(
            text = pluralStringResource(Res.plurals.groups_members, invitation.memberCount, invitation.memberCount),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            modifier = Modifier.padding(top = PlazaSpacing.sm),
        ) {
            PlazaButton(
                text = stringResource(Res.string.invitation_decline),
                onClick = { onIntent(GroupsIntent.DeclineInvitationClicked(invitation.id)) },
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
            PlazaButton(
                text = stringResource(Res.string.invitation_accept),
                onClick = { onIntent(GroupsIntent.AcceptInvitationClicked(invitation.id)) },
                // The screen's primary action is the new group.
                style = PlazaButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** What friends owe me and what I owe them over all groups: one line per currency, never converted. */
@Composable
private fun Totals(owedToMe: List<String>, owedByMe: List<String>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(PlazaRadius.xl),
        color = PlazaTheme.colors.brandPrimary,
        contentColor = PlazaTheme.colors.onBrand,
    ) {
        Row(Modifier.padding(PlazaSpacing.md), horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
            if (owedToMe.isNotEmpty()) {
                TotalColumn(stringResource(Res.string.groups_you_are_owed), owedToMe, Modifier.weight(1f))
            }
            if (owedByMe.isNotEmpty()) {
                TotalColumn(stringResource(Res.string.groups_you_owe), owedByMe, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TotalColumn(label: String, amounts: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = PlazaTheme.typography.label)
        amounts.forEach { amount ->
            // Never break an amount over two lines: a long one, or a large system font, gets smaller digits (ADR-010).
            Text(
                text = amount,
                style = PlazaTheme.typography.headline,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = MinTotalSize, maxFontSize = MaxTotalSize),
            )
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

private val MinTotalSize = 12.sp
private val MaxTotalSize = 24.sp

private val previewGroups = listOf(
    GroupItem("lviv", "Weekend in Lviv", 4, BalanceUi.YouAreOwed("+₴ 230,00")),
    GroupItem("flat", "Flat on Khreshchatyk", 3, BalanceUi.YouOwe("−₴ 1 450,00")),
    GroupItem("bukovel", "Ski trip to Bukovel", 6, BalanceUi.Settled),
    GroupItem("berlin", "KotlinConf Berlin", 1, BalanceUi.YouAreOwed("+€ 42,50")),
)

private val previewState = GroupsUiState(
    isLoading = false,
    groups = previewGroups,
    owedToMe = listOf("₴ 230,00", "€ 42,50"),
    owedByMe = listOf("₴ 1 450,00"),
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
    PreviewScreen(previewState, dark = true)
}

@Preview
@Composable
private fun GroupsContentLightPreview() {
    PreviewScreen(previewState, dark = false)
}

@Preview
@Composable
private fun GroupsUnsentPreview() {
    val groups = previewGroups.mapIndexed { index, group -> group.copy(isUnsent = index == 0) }
    PreviewScreen(
        previewState.copy(groups = groups, lostChanges = LostChangesUi("Flat on Khreshchatyk", isGroupGone = false)),
        dark = false,
    )
}

@Preview
@Composable
private fun GroupsInvitationPreview() {
    PreviewScreen(
        previewState.copy(invitations = listOf(InvitationItem("trip", "Ski trip to Bukovel", "Andrii", 4))),
        dark = false,
    )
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
