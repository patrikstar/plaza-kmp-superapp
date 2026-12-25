package io.github.patrikstar.plaza.feature.profile.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.profile.ui.deleteprofile.DeleteProfileRoute
import io.github.patrikstar.plaza.feature.profile.ui.editprofile.EditProfileRoute
import io.github.patrikstar.plaza.feature.profile.ui.profile.ProfileScreenRoute

/** Every `ProfileRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.profileEntries() {
    entry<ProfileRoute.Profile> { ProfileScreenRoute() }
    entry<ProfileRoute.EditProfile> { route -> EditProfileRoute(route) }
    entry<ProfileRoute.DeleteProfile> { DeleteProfileRoute() }
}
