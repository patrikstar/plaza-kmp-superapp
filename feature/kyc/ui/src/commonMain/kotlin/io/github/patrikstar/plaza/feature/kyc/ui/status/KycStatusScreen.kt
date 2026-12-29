package io.github.patrikstar.plaza.feature.kyc.ui.status

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PullToRefresh
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.component.fillScrollable
import io.github.patrikstar.plaza.core.designsystem.component.pullToRefresh
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusIntent
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusUi
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusUiState
import io.github.patrikstar.plaza.feature.kyc.presentation.status.KycStatusViewModel
import io.github.patrikstar.plaza.feature.kyc.ui.resources.Res
import io.github.patrikstar.plaza.feature.kyc.ui.resources.ic_kyc
import io.github.patrikstar.plaza.feature.kyc.ui.resources.sandbox_note
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_approved_action
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_approved_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_approved_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_loading
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_new_action
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_new_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_new_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_rejected_action
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_rejected_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_rejected_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_review_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_review_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_started_action
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_started_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_started_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.status_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun KycStatusRoute(
    modifier: Modifier = Modifier,
    viewModel: KycStatusViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    KycStatusScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        refresh = viewModel.pullToRefresh(overlays, isEnabled = state.status != null),
    )
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun KycStatusScreen(
    state: KycStatusUiState,
    onIntent: (KycStatusIntent) -> Unit,
    modifier: Modifier = Modifier,
    refresh: PullToRefresh? = null,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.status_title),
        modifier = modifier,
        refresh = refresh,
        onBack = { onIntent(KycStatusIntent.BackClicked) },
    ) { contentPadding ->
        when (state.status) {
            null -> LoadingPlaceholder(stringResource(Res.string.status_loading), contentPadding) {
                repeat(2) { SkeletonCard(SkeletonRowLines) }
            }
            KycStatusUi.NotStarted -> Message(
                title = Res.string.status_new_title,
                body = stringResource(Res.string.status_new_body) + "\n\n" + stringResource(Res.string.sandbox_note),
                contentPadding = contentPadding,
                action = Res.string.status_new_action,
                onClick = { onIntent(KycStatusIntent.FillInClicked) },
            )
            KycStatusUi.Started -> Message(
                title = Res.string.status_started_title,
                body = stringResource(Res.string.status_started_body),
                contentPadding = contentPadding,
                action = Res.string.status_started_action,
                onClick = { onIntent(KycStatusIntent.FillInClicked) },
            )
            KycStatusUi.InReview -> Message(
                title = Res.string.status_review_title,
                body = stringResource(Res.string.status_review_body),
                contentPadding = contentPadding,
            )
            KycStatusUi.Approved -> Message(
                title = Res.string.status_approved_title,
                body = stringResource(Res.string.status_approved_body, state.fullName, state.documentEnding),
                contentPadding = contentPadding,
                action = Res.string.status_approved_action,
                onClick = { onIntent(KycStatusIntent.OpenBankClicked) },
            )
            KycStatusUi.Rejected -> Message(
                title = Res.string.status_rejected_title,
                body = stringResource(Res.string.status_rejected_body),
                contentPadding = contentPadding,
                action = Res.string.status_rejected_action,
                onClick = { onIntent(KycStatusIntent.FillInClicked) },
            )
        }
    }
}

@Composable
private fun Message(
    title: StringResource,
    body: String,
    contentPadding: PaddingValues,
    action: StringResource? = null,
    onClick: () -> Unit = {},
) {
    StateMessage(
        title = stringResource(title),
        body = body,
        contentPadding = contentPadding,
        modifier = Modifier.fillScrollable(),
        icon = painterResource(Res.drawable.ic_kyc),
        action = action?.let { { PlazaButton(text = stringResource(it), onClick = onClick) } },
    )
}

@Preview
@Composable
private fun KycStatusNewPreview() {
    PlazaTheme(darkTheme = true) { KycStatusScreen(KycStatusUiState(KycStatusUi.NotStarted), onIntent = {}) }
}

@Preview
@Composable
private fun KycStatusApprovedPreview() {
    PlazaTheme(darkTheme = false) {
        KycStatusScreen(KycStatusUiState(KycStatusUi.Approved, "Olena Koval", "6789"), onIntent = {})
    }
}

@Preview
@Composable
private fun KycStatusRejectedPreview() {
    PlazaTheme(darkTheme = true) { KycStatusScreen(KycStatusUiState(KycStatusUi.Rejected), onIntent = {}) }
}
