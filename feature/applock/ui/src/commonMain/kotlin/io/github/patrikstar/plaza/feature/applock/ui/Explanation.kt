package io.github.patrikstar.plaza.feature.applock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.patrikstar.plaza.core.designsystem.component.PlazaMark
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** The top of a screen that offers something: what it is and what it means. */
@Composable
internal fun Explanation(title: String, paragraphs: List<String>, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
        modifier = modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xl),
    ) {
        PlazaMark(Modifier.padding(bottom = PlazaSpacing.md))
        Text(
            title,
            style = PlazaTheme.typography.headline,
            color = PlazaTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        paragraphs.forEach { text ->
            Text(
                text,
                style = PlazaTheme.typography.body,
                color = PlazaTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
