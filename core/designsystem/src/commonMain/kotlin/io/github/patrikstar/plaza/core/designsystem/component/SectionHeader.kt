package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** A small heading above a group of cards ("Members", "Expenses"). Exposed as a heading to screen readers. */
@Composable
public fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = PlazaTheme.typography.label,
        color = PlazaTheme.colors.textSecondary,
        modifier = modifier
            .padding(top = PlazaSpacing.md, start = PlazaSpacing.xxs)
            .semantics { heading() },
    )
}

/** [SectionHeader] as a lazy list item. [text] is composable so callers can pass `stringResource(…)`. */
public fun LazyListScope.sectionHeader(key: Any, text: @Composable () -> String) {
    item(key = key) { SectionHeader(text()) }
}

@Preview
@Composable
private fun SectionHeaderPreview() {
    PlazaTheme(darkTheme = true) {
        SectionHeader("Members")
    }
}
