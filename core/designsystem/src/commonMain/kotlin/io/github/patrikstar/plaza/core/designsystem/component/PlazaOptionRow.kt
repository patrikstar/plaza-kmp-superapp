package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** One of several options in a column, only one of which can be [selected]. The column is a `selectableGroup()`. */
@Composable
public fun PlazaOptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = PlazaSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row handles the click and announces the state; the button only draws it.
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = PlazaTheme.colors.brandPrimary),
        )
        Text(
            text = text,
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            modifier = Modifier.padding(start = PlazaSpacing.sm),
        )
    }
}

@Preview
@Composable
private fun PlazaOptionRowPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            PlazaOptionRow("English", selected = true, onClick = {})
            PlazaOptionRow("Українська", selected = false, onClick = {})
        }
    }
}
