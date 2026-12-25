package io.github.patrikstar.plaza.feature.profile.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.component.PersonLabels
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.profile.ui.resources.Res
import io.github.patrikstar.plaza.feature.profile.ui.resources.profile_name
import org.jetbrains.compose.resources.stringResource

/** The same words on the profile page and in the sheet that changes it. */
@Composable
internal fun ProfilePart.label(): String = when (this) {
    ProfilePart.Name -> stringResource(Res.string.profile_name)
    ProfilePart.BirthDate -> PersonLabels.birthDate
    ProfilePart.Country -> PersonLabels.country
    ProfilePart.Phone -> PersonLabels.phone
}
