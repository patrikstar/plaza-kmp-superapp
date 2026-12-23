package io.github.patrikstar.plaza.feature.auth.ui.form

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_password_required
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_password_too_long
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_password_too_short
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun newPasswordErrorText(error: NewPasswordError, minLength: Int, maxLength: Int): String = when (error) {
    NewPasswordError.Required -> stringResource(Res.string.sign_in_password_required)
    NewPasswordError.TooShort -> stringResource(Res.string.sign_up_password_too_short, minLength)
    NewPasswordError.TooLong -> stringResource(Res.string.sign_up_password_too_long, maxLength)
}
