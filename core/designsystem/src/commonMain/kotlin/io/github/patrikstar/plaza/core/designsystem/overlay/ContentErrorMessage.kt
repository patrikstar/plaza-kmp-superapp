package io.github.patrikstar.plaza.core.designsystem.overlay

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_general_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_body
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_error_no_internet_title
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_retry
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import org.jetbrains.compose.resources.stringResource

/**
 * A root screen's content failed to load (ADR-017 Amendment 2): the message in place of the content, with Retry.
 * Not a dialog, so system Back still leaves the app. Render it first in the screen's `when`, before the skeleton:
 * `overlays.contentError?.let { ContentErrorMessage(it, viewModel::onContentRetry, contentPadding) }`.
 */
@Composable
public fun ContentErrorMessage(
    error: ContentError,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val offline = error.isNoConnection
    val title = if (offline) Res.string.plaza_error_no_internet_title else Res.string.plaza_error_general_title
    val body = if (offline) Res.string.plaza_error_no_internet_body else Res.string.plaza_error_general_body
    StateMessage(
        title = stringResource(title),
        body = stringResource(body),
        contentPadding = contentPadding,
        modifier = modifier,
    ) {
        PlazaButton(text = stringResource(Res.string.plaza_retry), onClick = onRetry)
    }
}

@Preview
@Composable
private fun ContentErrorNoInternetPreview() {
    PlazaTheme(darkTheme = true) {
        ContentErrorMessage(ContentError(ClientErrorCodes.NO_CONNECTION), onRetry = {}, PaddingValues(PlazaSpacing.md))
    }
}

@Preview
@Composable
private fun ContentErrorGeneralPreview() {
    PlazaTheme(darkTheme = false) {
        ContentErrorMessage(ContentError("common.unknown"), onRetry = {}, PaddingValues(PlazaSpacing.md))
    }
}
