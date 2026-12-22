package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.painterResource

/**
 * A centered title + explanation for screens with nothing to show (empty list, not found, failed load), with an
 * optional decorative [icon] above and an [action] below (e.g. Retry). The title is a heading, so screen reader users can jump straight to it.
 * SwiftUI uses the system `ContentUnavailableView` instead.
 */
@Composable
public fun StateMessage(
    title: String,
    body: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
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
        if (icon != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(IconBadgeSize)
                    .background(PlazaTheme.colors.surfaceMuted, CircleShape),
            ) {
                // The title says it all; the icon is decoration.
                Icon(painter = icon, contentDescription = null, tint = PlazaTheme.colors.textSecondary)
            }
            Spacer(Modifier.height(PlazaSpacing.md))
        }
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

/** The same for one section of a screen that shows other things too: a card with a title and what to do about it. */
@Composable
public fun SectionMessage(title: String, body: String, modifier: Modifier = Modifier) {
    PlazaCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = PlazaTheme.typography.title,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.xs),
        )
        Text(
            text = body,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = PlazaSpacing.xs),
        )
    }
}

private val IconBadgeSize = 72.dp

@Preview
@Composable
private fun SectionMessagePreview() {
    PlazaTheme(darkTheme = false) {
        SectionMessage(title = "No expenses yet", body = "Add the first one: who paid, and how to split it.")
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
            icon = painterResource(Res.drawable.ic_arrow_back),
        )
    }
}
