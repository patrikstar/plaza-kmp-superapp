package io.github.patrikstar.plaza.core.designsystem.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_cancel
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_go_back
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_loading
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_not_found_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_not_found_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_ok
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_retry
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.LocalScreensGuard
import io.github.patrikstar.plaza.core.designsystem.window.reportsUserActions
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.presentation.ScreenOverlays
import org.jetbrains.compose.resources.stringResource

/**
 * Renders a ViewModel's overlay layer (ADR-017): a blocking loading dialog while [ScreenOverlays.isLoading], and the
 * top dialog. Place it once in the screen's Route, next to the screen content.
 *
 * @param onDismiss the user closed a dialog: pass `viewModel::onDialogDismissed`.
 * @param onAction the user pressed a button of a blocking load dialog ([ScreenDialog.LoadFailed],
 *   [ScreenDialog.NotFound]): pass `viewModel::onDialogAction`. No default: those dialogs close only through their
 *   buttons, so a screen that forgot it would be stuck.
 * @param featureDialog renders the screen's own [ScreenDialog.FeatureDialog]s; the common ones are handled here.
 */
@Composable
public fun ScreenOverlays(
    overlays: ScreenOverlays,
    onDismiss: (ScreenDialog) -> Unit,
    onAction: (ScreenDialog, ScreenDialogAction) -> Unit,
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
        is ScreenDialog.LoadFailed -> BlockingDialog(
            title = stringResource(
                if (dialog.isNoConnection) {
                    Res.string.plaza_error_no_internet_title
                } else {
                    Res.string.plaza_error_general_title
                },
            ),
            body = stringResource(
                if (dialog.isNoConnection) {
                    Res.string.plaza_error_no_internet_body
                } else {
                    Res.string.plaza_error_general_body
                },
            ),
            onRetry = { onAction(dialog, ScreenDialogAction.Retry) },
            onBack = if (dialog.canGoBack) ({ onAction(dialog, ScreenDialogAction.Back) }) else null,
        )
        ScreenDialog.NotFound -> BlockingDialog(
            title = stringResource(Res.string.plaza_not_found_title),
            body = stringResource(Res.string.plaza_not_found_body),
            onRetry = null,
            onBack = { onAction(dialog, ScreenDialogAction.Back) },
        )
        is ScreenDialog.FeatureDialog -> featureDialog(dialog) { onDismiss(dialog) }
    }
}

/**
 * The screen has nothing to show without the user's decision: no tap outside, no system back — only the buttons.
 * Retry is the main action, Back sits next to it. Centered like [MessageDialog], to read like the iOS alert.
 */
@Composable
private fun BlockingDialog(
    title: String,
    body: String,
    onRetry: (() -> Unit)?,
    onBack: (() -> Unit)?,
) {
    if (LocalScreensGuard.current.isHidden) return
    val buttonStyle = PlazaTheme.typography.label.copy(fontWeight = FontWeight.SemiBold)
    AlertDialog(
        onDismissRequest = {},
        modifier = Modifier.reportsUserActions(),
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        confirmButton = {
            val main = onRetry ?: onBack
            if (main != null) {
                val label = if (onRetry != null) Res.string.plaza_retry else Res.string.plaza_go_back
                TextButton(onClick = main) { Text(stringResource(label), style = buttonStyle) }
            }
        },
        dismissButton = if (onRetry != null && onBack != null) {
            {
                TextButton(onClick = onBack) {
                    Text(stringResource(Res.string.plaza_go_back), style = buttonStyle)
                }
            }
        } else {
            null
        },
        title = { CenteredText(title, PlazaTheme.typography.title) },
        text = { CenteredText(body, PlazaTheme.typography.body) },
        shape = RoundedCornerShape(PlazaRadius.xl),
        containerColor = PlazaTheme.colors.surfaceRaised,
        titleContentColor = PlazaTheme.colors.textPrimary,
        textContentColor = PlazaTheme.colors.textSecondary,
    )
}

@Composable
private fun CenteredText(text: String, style: TextStyle) {
    Text(text, style = style, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** Not dismissable: it goes away when the work finishes (`launchWithLoading` guarantees that). */
@Composable
private fun LoadingDialog() {
    if (LocalScreensGuard.current.isHidden) return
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
    if (LocalScreensGuard.current.isHidden) return
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.reportsUserActions(),
        confirmButton = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) {
                    Text(confirmText, style = PlazaTheme.typography.label.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        },
        title = {
            Text(
                title,
                style = PlazaTheme.typography.title,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                body,
                style = PlazaTheme.typography.body,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        shape = RoundedCornerShape(PlazaRadius.xl),
        containerColor = PlazaTheme.colors.surfaceRaised,
        titleContentColor = PlazaTheme.colors.textPrimary,
        textContentColor = PlazaTheme.colors.textSecondary,
    )
}

/**
 * Asks before an action that can't be undone ("Remove Olena?"). [onConfirm] runs the action; the caller also closes
 * the dialog there. [isDestructive] colors the confirm button as a warning. Cancel, tap outside and back dismiss.
 *
 * @param mustAnswer only the buttons close it, for a question where a tap outside would be the wrong answer.
 */
@Composable
public fun ConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
    dismissText: String = stringResource(Res.string.plaza_cancel),
    mustAnswer: Boolean = false,
) {
    if (LocalScreensGuard.current.isHidden) return
    val buttonStyle = PlazaTheme.typography.label.copy(fontWeight = FontWeight.SemiBold)
    AlertDialog(
        onDismissRequest = { if (!mustAnswer) onDismiss() },
        modifier = Modifier.reportsUserActions(),
        properties = DialogProperties(dismissOnBackPress = !mustAnswer, dismissOnClickOutside = !mustAnswer),
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmText,
                    style = buttonStyle,
                    color = if (isDestructive) PlazaTheme.colors.amountNegative else PlazaTheme.colors.brandPrimary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText, style = buttonStyle) }
        },
        title = { CenteredText(title, PlazaTheme.typography.title) },
        text = { CenteredText(body, PlazaTheme.typography.body) },
        shape = RoundedCornerShape(PlazaRadius.xl),
        containerColor = PlazaTheme.colors.surfaceRaised,
        titleContentColor = PlazaTheme.colors.textPrimary,
        textContentColor = PlazaTheme.colors.textSecondary,
    )
}

/** One button of a [ChoiceDialog]. */
public data class DialogChoice(
    val text: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
)

/**
 * Like [ConfirmDialog], for an action that can be done in more than one way ("Remove Olena: split her shares / keep
 * them"). The choices are stacked full width, so long labels fit; Cancel comes last.
 */
@Composable
public fun ChoiceDialog(
    title: String,
    body: String,
    choices: List<DialogChoice>,
    onDismiss: () -> Unit,
    dismissText: String = stringResource(Res.string.plaza_cancel),
) {
    if (LocalScreensGuard.current.isHidden) return
    val buttonStyle = PlazaTheme.typography.label.copy(fontWeight = FontWeight.SemiBold)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.reportsUserActions(),
        confirmButton = {
            Column(modifier = Modifier.fillMaxWidth()) {
                choices.forEach { choice ->
                    TextButton(onClick = choice.onClick, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            choice.text,
                            style = buttonStyle,
                            textAlign = TextAlign.Center,
                            color = if (choice.isDestructive) {
                                PlazaTheme.colors.amountNegative
                            } else {
                                PlazaTheme.colors.brandPrimary
                            },
                        )
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(dismissText, style = buttonStyle)
                }
            }
        },
        title = { CenteredText(title, PlazaTheme.typography.title) },
        text = { CenteredText(body, PlazaTheme.typography.body) },
        shape = RoundedCornerShape(PlazaRadius.xl),
        containerColor = PlazaTheme.colors.surfaceRaised,
        titleContentColor = PlazaTheme.colors.textPrimary,
        textContentColor = PlazaTheme.colors.textSecondary,
    )
}

@Preview
@Composable
private fun ChoiceDialogPreview() {
    PlazaTheme(darkTheme = false) {
        ChoiceDialog(
            title = "Remove Olena?",
            body = "What happens to her shares of expenses?",
            choices = listOf(
                DialogChoice("Split among the others", onClick = {}),
                DialogChoice("Keep her shares", onClick = {}, isDestructive = true),
            ),
            onDismiss = {},
        )
    }
}

@Preview
@Composable
private fun ConfirmDialogPreview() {
    PlazaTheme(darkTheme = true) {
        ConfirmDialog(
            title = "Delete expense?",
            body = "Balances will be recalculated.",
            confirmText = "Delete",
            onConfirm = {},
            onDismiss = {},
            isDestructive = true,
        )
    }
}

@Preview
@Composable
private fun NoInternetLightPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(
            ScreenOverlays(dialogs = listOf(ScreenDialog.NoInternet)),
            onDismiss = {},
            onAction = { _, _ -> },
        )
    }
}

@Preview
@Composable
private fun GeneralErrorDarkPreview() {
    PlazaTheme(darkTheme = true) {
        ScreenOverlays(
            ScreenOverlays(dialogs = listOf(ScreenDialog.GeneralError)),
            onDismiss = {},
            onAction = { _, _ -> },
        )
    }
}

@Preview
@Composable
private fun NoInternetDarkPreview() {
    PlazaTheme(darkTheme = true) {
        ScreenOverlays(
            ScreenOverlays(dialogs = listOf(ScreenDialog.NoInternet)),
            onDismiss = {},
            onAction = { _, _ -> },
        )
    }
}

@Preview
@Composable
private fun GeneralErrorLightPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(
            ScreenOverlays(dialogs = listOf(ScreenDialog.GeneralError)),
            onDismiss = {},
            onAction = { _, _ -> },
        )
    }
}

@Preview
@Composable
private fun LoadFailedPreview() {
    PlazaTheme(darkTheme = true) {
        ScreenOverlays(
            ScreenOverlays(dialogs = listOf(ScreenDialog.LoadFailed("client.network.no_connection", canGoBack = true))),
            onDismiss = {},
            onAction = { _, _ -> },
        )
    }
}

@Preview
@Composable
private fun NotFoundPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(ScreenOverlays(dialogs = listOf(ScreenDialog.NotFound)), onDismiss = {}, onAction = { _, _ -> })
    }
}

@Preview
@Composable
private fun LoadingPreview() {
    PlazaTheme(darkTheme = false) {
        ScreenOverlays(ScreenOverlays(loadingCount = 1), onDismiss = {}, onAction = { _, _ -> })
    }
}
