package io.github.patrikstar.plaza.feature.auth.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_name
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_birth_date_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_country_label
import io.github.patrikstar.plaza.feature.auth.ui.resources.sign_up_phone_label
import org.jetbrains.compose.resources.stringResource

/** The same words on the account page and in the sheet that changes it. */
@Composable
internal fun ProfilePart.label(): String = stringResource(
    when (this) {
        ProfilePart.Name -> Res.string.account_name
        ProfilePart.BirthDate -> Res.string.sign_up_birth_date_label
        ProfilePart.Country -> Res.string.sign_up_country_label
        ProfilePart.Phone -> Res.string.sign_up_phone_label
    },
)
