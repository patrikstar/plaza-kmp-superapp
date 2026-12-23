package io.github.patrikstar.plaza.feature.auth.ui.intro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaMark
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SettingsButton
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroDialog
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroIntent
import io.github.patrikstar.plaza.feature.auth.presentation.intro.IntroViewModel
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_demo
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_demo_confirm
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_demo_confirm_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_demo_confirm_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_log_in
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_sign_up
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_tagline
import io.github.patrikstar.plaza.feature.auth.ui.resources.intro_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The start screen while signed out. A root screen: system Back leaves the app. */
@Composable
public fun IntroRoute(modifier: Modifier = Modifier, viewModel: IntroViewModel = koinViewModel()) {
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    IntroScreen(onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                IntroDialog.ConfirmDemo -> ConfirmDialog(
                    title = stringResource(Res.string.intro_demo_confirm_title),
                    body = stringResource(Res.string.intro_demo_confirm_body),
                    confirmText = stringResource(Res.string.intro_demo_confirm),
                    onConfirm = { viewModel.onIntent(IntroIntent.DemoConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun IntroScreen(onIntent: (IntroIntent) -> Unit, modifier: Modifier = Modifier) {
    PlazaScreenScaffold(
        // The name stands under the mark, as on the splash screen.
        title = "",
        isTitleLarge = false,
        modifier = modifier,
        actions = { SettingsButton(onClick = { onIntent(IntroIntent.SettingsClicked) }) },
    ) { contentPadding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Brand(Modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xxl))
            Choices(onIntent)
        }
    }
}

@Composable
private fun Brand(modifier: Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlazaMark(Modifier.padding(bottom = PlazaSpacing.lg))
        Text(
            text = stringResource(Res.string.intro_title),
            style = PlazaTheme.typography.display,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(Res.string.intro_tagline),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Choices(onIntent: (IntroIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
        PlazaButton(
            text = stringResource(Res.string.intro_log_in),
            onClick = { onIntent(IntroIntent.LogInClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
        PlazaButton(
            text = stringResource(Res.string.intro_sign_up),
            onClick = { onIntent(IntroIntent.SignUpClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
        PlazaButton(
            text = stringResource(Res.string.intro_demo),
            onClick = { onIntent(IntroIntent.DemoClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun IntroDarkPreview() {
    PlazaTheme(darkTheme = true) { IntroScreen(onIntent = {}) }
}

@Preview
@Composable
private fun IntroLightPreview() {
    PlazaTheme(darkTheme = false) { IntroScreen(onIntent = {}) }
}
