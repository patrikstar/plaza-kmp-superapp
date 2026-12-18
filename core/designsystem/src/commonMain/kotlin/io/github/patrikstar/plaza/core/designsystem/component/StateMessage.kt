package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * A centered title + explanation for screens with nothing to show (empty list, not found, failed load), with an
 * optional [action] below (e.g. Retry). The title is a heading, so screen reader users can jump straight to it.
 * SwiftUI uses the system `ContentUnavailableView` instead.
 */
@Composable
public fun StateMessage(
    title: String,
    body: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = PlazaSpacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = PlazaTheme.typography.headline,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(PlazaSpacing.xs))
        Text(
            text = body,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(PlazaSpacing.lg))
            action()
        }
    }
}

@Preview
@Composable
private fun StateMessagePreview() {
    PlazaTheme(darkTheme = true) {
        StateMessage(
            title = "No groups yet",
            body = "Create a group to start splitting expenses with friends.",
            contentPadding = PaddingValues(PlazaSpacing.md),
        )
    }
}
