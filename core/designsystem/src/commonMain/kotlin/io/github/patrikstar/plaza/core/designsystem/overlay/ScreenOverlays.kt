package io.github.patrikstar.plaza.core.designsystem.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_loading
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_ok
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import org.jetbrains.compose.resources.stringResource

/**
 * Renders a ViewModel's overlay layer (ADR-017): a blocking loading dialog while [ScreenOverlays.isLoading], and the
 * top dialog. Place it once in the screen's Route, next to the screen content.
 *
 * @param onDismiss the user closed a dialog: pass `viewModel::onDialogDismissed`.
 * @param featureDialog renders the screen's own [ScreenDialog.FeatureDialog]s; the common ones are handled here.
 */
@Composable
public fun ScreenOverlays(
    overlays: ScreenOverlays,
    onDismiss: (ScreenDialog) -> Unit,
    featureDialog: @Composable (dialog: ScreenDialog.FeatureDialog, onDismiss: () -> Unit) -> Unit = { _, _ -> },
) {
    if (overlays.isLoading) LoadingDialog()

    when (val dialog = overlays.dialog) {
        null -> Unit
        ScreenDialog.GeneralError -> MessageDialog(
            title = stringResource(Res.string.plaza_error_general_title),
            body = stringResource(Res.string.plaza_error_general_body),
            onDismiss = { onDismiss(dialog) },
        )
        ScreenDialog.NoInternet -> MessageDialog(
            title = stringResource(Res.string.plaza_error_no_internet_title),
            body = stringResource(Res.string.plaza_error_no_internet_body),
            onDismiss = { onDismiss(dialog) },
        )
        is ScreenDialog.FeatureDialog -> featureDialog(dialog) { onDismiss(dialog) }
    }
}

/** Not dismissable: it goes away when the work finishes (`launchWithLoading` guarantees that). */
@Composable
private fun LoadingDialog() {
    val loading = stringResource(Res.string.plaza_loading)
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(PlazaRadius.lg),
            color = PlazaTheme.colors.surfaceRaised,
            modifier = Modifier.semantics { contentDescription = loading },
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(PlazaSpacing.lg)) {
                CircularProgressIndicator(color = PlazaTheme.colors.brandPrimary)
            }
        }
    }
}

/**
 * A title, a message and OK. Also used by features for simple feature dialogs.
 *
 * Title, text and the action are centered, so the dialog reads the same as its iOS-SwiftUI twin (a system `.alert`,
 * which iOS always centers) and matches Material 3's centered variant.
 */
@Composable
public fun MessageDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    confirmText: String = stringResource(Res.string.plaza_ok),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) {
                    Text(confirmText, style = PlazaTheme.typography.label.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        },
        title = {
            Text(title, style = PlazaTheme.typography.title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        text = {
            Text(body, style = PlazaTheme.typography.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        },
        shape = RoundedCornerShape(PlazaRadius.xl),
        containerColor = PlazaTheme.colors.surfaceRaised,
        titleContentColor = PlazaTheme.colors.textPrimary,
        textContentColor = PlazaTheme.colors.textSecondary,
    )
}

@Preview
@Composable
private fun NoInternetLightPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(ScreenOverlays(dialogs = listOf(ScreenDialog.NoInternet)), onDismiss = {})
    }
}

@Preview
@Composable
private fun GeneralErrorDarkPreview() {
    PlazaTheme(darkTheme = true) {
        ScreenOverlays(ScreenOverlays(dialogs = listOf(ScreenDialog.GeneralError)), onDismiss = {})
    }
}

@Preview
@Composable
private fun NoInternetDarkPreview() {
    PlazaTheme(darkTheme = true) {
        ScreenOverlays(ScreenOverlays(dialogs = listOf(ScreenDialog.NoInternet)), onDismiss = {})
    }
}

@Preview
@Composable
private fun GeneralErrorLightPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(ScreenOverlays(dialogs = listOf(ScreenDialog.GeneralError)), onDismiss = {})
    }
}

@Preview
@Composable
private fun LoadingPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(ScreenOverlays(loadingCount = 1), onDismiss = {})
    }
}
