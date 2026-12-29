package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.camera.CameraAccess
import io.github.patrikstar.plaza.core.camera.rememberCameraAccess
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.presentation.joincode.ScanCodeIntent
import io.github.patrikstar.plaza.feature.split.presentation.joincode.ScanCodeUiState
import io.github.patrikstar.plaza.feature.split.presentation.joincode.ScanCodeViewModel
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.ic_split
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_allow
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_denied_body
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_denied_title
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_foreign
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_hint
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_title
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_unavailable_body
import io.github.patrikstar.plaza.feature.split.ui.resources.scan_code_unavailable_title
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun ScanCodeRoute(modifier: Modifier = Modifier, viewModel: ScanCodeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ScanCodeScreen(viewModel::onIntent, modifier) { contentPadding ->
        when (val access = rememberCameraAccess()) {
            CameraAccess.Granted -> Scanner(state, contentPadding) {
                QrScanner(
                    onCode = { viewModel.onIntent(ScanCodeIntent.CodeScanned(it)) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // The system's dialog is over this screen.
            CameraAccess.Asking -> Unit
            is CameraAccess.Denied -> StateMessage(
                title = stringResource(Res.string.scan_code_denied_title),
                body = stringResource(Res.string.scan_code_denied_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_split),
                action = { PlazaButton(text = stringResource(Res.string.scan_code_allow), onClick = access.ask) },
            )
            CameraAccess.Unavailable -> StateMessage(
                title = stringResource(Res.string.scan_code_unavailable_title),
                body = stringResource(Res.string.scan_code_unavailable_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_split),
            )
        }
    }
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
private fun ScanCodeScreen(
    onIntent: (ScanCodeIntent) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.scan_code_title),
        modifier = modifier,
        onBack = { onIntent(ScanCodeIntent.BackClicked) },
        content = content,
    )
}

@Composable
private fun Scanner(state: ScanCodeUiState, contentPadding: PaddingValues, camera: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
    ) {
        Text(
            text = stringResource(if (state.isForeignCode) Res.string.scan_code_foreign else Res.string.scan_code_hint),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
        )
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(PlazaRadius.lg)).background(Color.Black),
        ) { camera() }
    }
}

@Preview
@Composable
private fun ScanCodePreview() {
    PlazaTheme(darkTheme = false) {
        ScanCodeScreen(onIntent = {}) { Scanner(ScanCodeUiState(isForeignCode = true), it) {} }
    }
}
