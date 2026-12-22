package io.github.patrikstar.plaza.feature.auth.ui.form

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_invalid
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_in_email_required
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun emailErrorText(error: EmailError): String = when (error) {
    EmailError.Required -> stringResource(Res.string.sign_in_email_required)
    EmailError.InvalidFormat -> stringResource(Res.string.sign_in_email_invalid)
}
