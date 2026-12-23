package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_close
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_search_clear
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.window.reportingTyping
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The search field of a [PlazaScreenScaffold]'s app bar: no box of its own, and a clear button once there is text.
 * The SwiftUI twin is the system `.searchable`.
 *
 * [focusOnOpen]: takes the focus when it first appears, so the keyboard opens with the search; not again after a
 * rotation or on the way back from another screen.
 */
@Composable
public fun PlazaSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusOnOpen: Boolean = true,
) {
    val focusRequester = remember { FocusRequester() }
    var wasFocused by rememberSaveable { mutableStateOf(!focusOnOpen) }
    LaunchedEffect(Unit) {
        if (!wasFocused) {
            wasFocused = true
            focusRequester.requestFocus()
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = value,
        onValueChange = reportingTyping(onValueChange),
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        placeholder = {
            Text(placeholder, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textSecondary)
        },
        trailingIcon = if (value.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(painterResource(Res.drawable.ic_close), stringResource(Res.string.plaza_search_clear))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Results follow the typing: the key only makes room for them.
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        textStyle = PlazaTheme.typography.body,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Preview
@Composable
private fun PlazaSearchFieldPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaScreenScaffold(
            title = "Regular account",
            onBack = {},
            searchField = { PlazaSearchField("Café", {}, "Search", focusOnOpen = false) },
        ) {}
    }
}
