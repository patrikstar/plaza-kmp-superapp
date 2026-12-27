package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme

/** Small secondary text: a note, or a detail under something more important. */
@Composable
public fun PlazaCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
    )
}

/** A small [label] with its [value] under it, to read in a card. A row of a list is a [PlazaValueRow]. */
@Composable
public fun PlazaLabeledText(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        PlazaCaption(label)
        Text(value, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
    }
}

@Preview
@Composable
private fun PlazaLabeledTextPreview() {
    PlazaTheme(darkTheme = true) { PlazaLabeledText("Recipient", "Olena Koval") }
}
