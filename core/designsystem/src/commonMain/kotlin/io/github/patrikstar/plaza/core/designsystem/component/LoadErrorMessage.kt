package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/** A part of a list didn't load, such as its next page: [text] says which, inside the list. */
@Composable
public fun LoadErrorMessage(text: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(PlazaSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = PlazaTheme.typography.body)
        TextButton(onClick = onRetry) { Text(PlazaStrings.retry()) }
    }
}

@Preview
@Composable
private fun LoadErrorMessagePreview() {
    PlazaTheme(darkTheme = false) { LoadErrorMessage("Couldn't load the listings", onRetry = {}) }
}
