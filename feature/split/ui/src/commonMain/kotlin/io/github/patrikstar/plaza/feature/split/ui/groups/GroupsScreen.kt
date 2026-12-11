package io.github.patrikstar.plaza.feature.split.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.groups.BalanceUi
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupItem
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsEffect
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsIntent
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsUiState
import io.github.patrikstar.plaza.feature.split.presentation.groups.GroupsViewModel
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_coming_soon
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_body
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_empty_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_members
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_open_action
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_settled
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_title
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_are_owed
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_you_owe
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Stateful entry: gets the ViewModel from Koin (scoped to the current ViewModelStoreOwner — the Activity on Android,
 * the hosting view controller on iOS), collects state and effects, and delegates rendering to [GroupsScreen].
 */
@Composable
public fun GroupsRoute(
    modifier: Modifier = Modifier,
    viewModel: GroupsViewModel = koinViewModel(),
) {
    // collectAsStateWithLifecycle stops collecting below STARTED (app in background) — no wasted work.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is GroupsEffect.ShowGroupDetailsComingSoon ->
                // getString (suspend), not stringResource: we are inside a coroutine, not in composition.
                snackbarHostState.showSnackbar(getString(Res.string.groups_coming_soon, effect.groupName))
        }
    }

    GroupsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/** Stateless rendering: state in, intents out. Previews and UI tests use this directly. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupsScreen(
    state: GroupsUiState,
    onIntent: (GroupsIntent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    // Material pattern: a large title that collapses into a small app bar on scroll
    // (the iOS counterpart is NavigationStack's large title — same idea, platform-native look).
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val canvas = PlazaTheme.colors.bgCanvas

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = canvas,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(Res.string.groups_title)) },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = canvas, scrolledContainerColor = canvas),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        // Scaffold's innerPadding already includes the system bars (edge-to-edge): content scrolls behind
        // the navigation bar but the last item can still be scrolled above it.
        val contentPadding = PaddingValues(
            start = PlazaSpacing.md,
            top = innerPadding.calculateTopPadding() + PlazaSpacing.xs,
            end = PlazaSpacing.md,
            bottom = innerPadding.calculateBottomPadding() + PlazaSpacing.md,
        )
        when {
            state.isLoading -> GroupsSkeleton(contentPadding)
            state.isEmpty -> GroupsEmpty(contentPadding)
            else -> GroupsList(state.groups, onIntent, contentPadding)
        }
    }
}

@Composable
private fun GroupsList(groups: List<GroupItem>, onIntent: (GroupsIntent) -> Unit, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        // Stable keys: rows keep their state and animate correctly when the list changes.
        items(groups, key = { it.id }) { group ->
            GroupRow(group = group, onClick = { onIntent(GroupsIntent.GroupClicked(group.id)) })
        }
    }
}

@Composable
private fun GroupRow(group: GroupItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(PlazaRadius.lg)
    PlazaCard(
        modifier = Modifier
            .fillMaxWidth()
            // clip first: the ripple must follow the card's rounded shape.
            .clip(shape)
            // clickable merges the row into ONE TalkBack element: "Weekend in Lviv, 4 members, You are owed …,
            // double-tap to open group".
            .clickable(onClickLabel = stringResource(Res.string.groups_open_action), onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = PlazaTheme.typography.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(Res.plurals.groups_members, group.memberCount, group.memberCount),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
            Spacer(Modifier.width(PlazaSpacing.sm))
            BalanceColumn(group.balance)
        }
    }
}

@Composable
private fun BalanceColumn(balance: BalanceUi) {
    Column(horizontalAlignment = Alignment.End) {
        when (balance) {
            is BalanceUi.YouAreOwed -> LabeledAmount(
                label = stringResource(Res.string.groups_you_are_owed),
                amount = balance.amount,
                direction = AmountDirection.Positive,
            )
            is BalanceUi.YouOwe -> LabeledAmount(
                label = stringResource(Res.string.groups_you_owe),
                amount = balance.amount,
                direction = AmountDirection.Negative,
            )
            BalanceUi.Settled -> Text(
                text = stringResource(Res.string.groups_settled),
                style = PlazaTheme.typography.label,
                color = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun LabeledAmount(label: String, amount: String, direction: AmountDirection) {
    // The label is hidden from accessibility; the amount reads "You are owed 230,00 ₴" instead of "+₴ 230,00"
    // (screen readers announce "+" and "−" literally; the words already carry the direction).
    Text(
        text = label,
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
        modifier = Modifier.clearAndSetSemantics { },
    )
    AmountText(
        formattedAmount = amount,
        direction = direction,
        accessibilityLabel = "$label ${amount.withoutSign()}",
    )
}

/** "+₴ 230,00" / "−₴ 1 450,00" -> "₴ 230,00" for screen readers. */
private fun String.withoutSign(): String = removePrefix("+").removePrefix("−")

/** Skeleton instead of a spinner: shows the layout that is coming, so content doesn't "jump" when it arrives. */
@Composable
private fun GroupsSkeleton(contentPadding: PaddingValues) {
    val loading = stringResource(Res.string.groups_loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            // One announcement for the whole placeholder block instead of silence.
            .clearAndSetSemantics { contentDescription = loading },
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        repeat(3) {
            PlazaCard(modifier = Modifier.fillMaxWidth()) {
                SkeletonBar(width = 160.dp, height = 20.dp)
                SkeletonBar(width = 80.dp, height = 12.dp)
            }
        }
    }
}

@Composable
private fun SkeletonBar(width: Dp, height: Dp) {
    Box(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(PlazaRadius.sm))
            .background(PlazaTheme.colors.surfaceRaised),
    )
}

@Composable
private fun GroupsEmpty(contentPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = PlazaSpacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(Res.string.groups_empty_title),
            style = PlazaTheme.typography.headline,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(PlazaSpacing.xs))
        Text(
            text = stringResource(Res.string.groups_empty_body),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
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
        GroupsScreen(state = state, onIntent = {}, snackbarHostState = remember { SnackbarHostState() })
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
