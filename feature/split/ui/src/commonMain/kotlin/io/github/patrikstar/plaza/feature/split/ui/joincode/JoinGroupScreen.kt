package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaOptionRow
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.joincode.FreeNameItem
import io.github.patrikstar.plaza.feature.split.presentation.joincode.JoinGroupIntent
import io.github.patrikstar.plaza.feature.split.presentation.joincode.JoinGroupUiState
import io.github.patrikstar.plaza.feature.split.presentation.joincode.JoinGroupViewModel
import io.github.patrikstar.plaza.feature.split.presentation.joincode.WhoAmI
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.groups_members
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_split
import io.github.patrikstar.plaza.feature.split.ui.resources.invitation_accept
import io.github.patrikstar.plaza.feature.split.ui.resources.invitation_body
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_ended_body
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_ended_title
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_name_taken
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_new_here
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_title
import io.github.patrikstar.plaza.feature.split.ui.resources.join_group_who
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun JoinGroupRoute(
    code: String,
    modifier: Modifier = Modifier,
    viewModel: JoinGroupViewModel = koinViewModel(key = code) { parametersOf(code) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    JoinGroupScreen(state, viewModel::onIntent, modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun JoinGroupScreen(
    state: JoinGroupUiState,
    onIntent: (JoinGroupIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasOffer = !state.isLoading && !state.hasEnded
    PlazaScreenScaffold(
        title = stringResource(Res.string.join_group_title),
        modifier = modifier,
        onBack = { onIntent(JoinGroupIntent.BackClicked) },
        actionBar = if (hasOffer) {
            {
                PlazaButton(
                    text = stringResource(Res.string.invitation_accept),
                    onClick = { onIntent(JoinGroupIntent.JoinClicked) },
                    modifier = Modifier.weight(1f),
                    enabled = state.canJoin,
                )
            }
        } else {
            null
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.join_group_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines)
            }
            state.hasEnded -> StateMessage(
                title = stringResource(Res.string.join_group_ended_title),
                body = stringResource(Res.string.join_group_ended_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_split),
            )
            else -> Offer(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun Offer(state: JoinGroupUiState, onIntent: (JoinGroupIntent) -> Unit, contentPadding: PaddingValues) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        PlazaCard(Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(Res.string.invitation_body, state.invitedBy),
                style = PlazaTheme.typography.label,
                color = PlazaTheme.colors.textSecondary,
            )
            Text(
                text = state.groupName,
                style = PlazaTheme.typography.headline,
                modifier = Modifier.padding(top = PlazaSpacing.xxs),
            )
            Text(
                text = pluralStringResource(Res.plurals.groups_members, state.memberCount, state.memberCount),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
            )
        }
        if (state.names.isEmpty()) return@Column
        SectionHeader(stringResource(Res.string.join_group_who))
        if (state.isNameTaken) {
            Text(
                text = stringResource(Res.string.join_group_name_taken),
                modifier = Modifier.padding(horizontal = PlazaSpacing.xxs).semantics {
                    liveRegion = LiveRegionMode.Polite
                },
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.amountNegative,
            )
        }
        PlazaCard(Modifier.fillMaxWidth().selectableGroup()) {
            state.names.forEach { Choice(it.name, WhoAmI.Name(it.memberId), state, onIntent) }
            Choice(stringResource(Res.string.join_group_new_here), WhoAmI.NewHere, state, onIntent)
        }
    }
}

@Composable
private fun Choice(text: String, choice: WhoAmI, state: JoinGroupUiState, onIntent: (JoinGroupIntent) -> Unit) {
    PlazaOptionRow(
        text = text,
        selected = state.choice == choice,
        onClick = { onIntent(JoinGroupIntent.Chosen(choice)) },
    )
}

private val previewState = JoinGroupUiState(
    isLoading = false,
    groupName = "Ski trip to Bukovel",
    invitedBy = "Andrii",
    memberCount = 4,
    names = listOf(FreeNameItem("1", "Sofiia"), FreeNameItem("2", "Maksym")),
    choice = WhoAmI.Name("2"),
)

@Preview
@Composable
private fun JoinGroupLightPreview() {
    PlazaTheme(darkTheme = false) { JoinGroupScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun JoinGroupNameTakenDarkPreview() {
    PlazaTheme(darkTheme = true) {
        JoinGroupScreen(previewState.copy(choice = null, isNameTaken = true), onIntent = {})
    }
}

@Preview
@Composable
private fun JoinGroupEndedPreview() {
    PlazaTheme(darkTheme = false) {
        JoinGroupScreen(JoinGroupUiState(isLoading = false, hasEnded = true), onIntent = {})
    }
}
