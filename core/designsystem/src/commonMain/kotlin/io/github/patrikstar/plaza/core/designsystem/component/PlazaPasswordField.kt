package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_password_hide
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_password_show
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import org.jetbrains.compose.resources.stringResource

/**
 * A [PlazaTextField] for a password: masked, with a Show / Hide toggle, no autocorrect or suggestions. The SwiftUI
 * twin is a `SecureField` with the same toggle.
 */
@Composable
public fun PlazaPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var isVisible by rememberSaveable { mutableStateOf(false) }
    PlazaTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        errorText = errorText,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            autoCorrectEnabled = false,
            imeAction = imeAction,
        ),
        keyboardActions = keyboardActions,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            TextButton(onClick = { isVisible = !isVisible }) {
                Text(
                    text = stringResource(
                        if (isVisible) Res.string.plaza_password_hide else Res.string.plaza_password_show,
                    ),
                    style = PlazaTheme.typography.label,
                )
            }
        },
    )
}

@Preview
@Composable
private fun PlazaPasswordFieldPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            PlazaPasswordField(value = "plaza-demo", onValueChange = {}, label = "Password")
            PlazaPasswordField(value = "", onValueChange = {}, label = "Password", errorText = "Enter your password")
        }
    }
}
