package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeDialog
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeIntent
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeUiState
import io.github.patrikstar.plaza.feature.split.presentation.joincode.GroupCodeViewModel
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_loading
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_picture
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_title
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_turn_off
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_turn_off_body
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_turn_off_confirm
import io.github.patrikstar.plaza.feature.split.ui.resources.group_code_turn_off_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun GroupCodeRoute(
    groupId: String,
    modifier: Modifier = Modifier,
    viewModel: GroupCodeViewModel = koinViewModel(key = groupId) { parametersOf(groupId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    GroupCodeScreen(state, viewModel::onIntent, modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            if (dialog is GroupCodeDialog.ConfirmTurnOff) {
                ConfirmDialog(
                    title = stringResource(Res.string.group_code_turn_off_title),
                    body = stringResource(Res.string.group_code_turn_off_body),
                    confirmText = stringResource(Res.string.group_code_turn_off_confirm),
                    onConfirm = { viewModel.onIntent(GroupCodeIntent.TurnOffConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun GroupCodeScreen(
    state: GroupCodeUiState,
    onIntent: (GroupCodeIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.group_code_title),
        modifier = modifier,
        onBack = { onIntent(GroupCodeIntent.BackClicked) },
    ) { contentPadding ->
        if (state.isLoading) {
            LoadingPlaceholder(stringResource(Res.string.group_code_loading), contentPadding) {
                SkeletonCard(SkeletonRowLines)
            }
            return@PlazaScreenScaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(state.groupName, style = PlazaTheme.typography.headline, textAlign = TextAlign.Center)
            QrCode(state.link, stringResource(Res.string.group_code_picture, state.groupName))
            Text(
                text = stringResource(Res.string.group_code_body),
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (state.canTurnOff) {
                PlazaButton(
                    text = stringResource(Res.string.group_code_turn_off),
                    onClick = { onIntent(GroupCodeIntent.TurnOffClicked) },
                    modifier = Modifier.fillMaxWidth(),
                    style = PlazaButtonStyle.Secondary,
                )
            }
        }
    }
}

/** Dark on light with a margin in either theme: many scanners don't read an inverted one. */
@Composable
private fun QrCode(text: String, description: String) {
    Image(
        painter = rememberQrCodePainter(text),
        contentDescription = description,
        modifier = Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color.White, RoundedCornerShape(PlazaRadius.lg))
            .padding(PlazaSpacing.lg),
    )
}

private val previewState = GroupCodeUiState(
    isLoading = false,
    groupName = "Weekend in Lviv",
    link = "plaza://split/join/kJ3x9fQ2LmN8vR5tYw1ZbA",
    canTurnOff = true,
)

@Preview
@Composable
private fun GroupCodeLightPreview() {
    PlazaTheme(darkTheme = false) { GroupCodeScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun GroupCodeDarkPreview() {
    PlazaTheme(darkTheme = true) { GroupCodeScreen(previewState.copy(canTurnOff = false), onIntent = {}) }
}
