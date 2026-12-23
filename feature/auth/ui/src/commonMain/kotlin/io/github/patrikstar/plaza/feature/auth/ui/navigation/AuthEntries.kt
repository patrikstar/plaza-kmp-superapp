package io.github.patrikstar.plaza.feature.auth.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.ui.account.AccountRoute
import io.github.patrikstar.plaza.feature.auth.ui.deleteaccount.DeleteAccountRoute
import io.github.patrikstar.plaza.feature.auth.ui.editprofile.EditProfileRoute
import io.github.patrikstar.plaza.feature.auth.ui.forgotpassword.ForgotPasswordRoute
import io.github.patrikstar.plaza.feature.auth.ui.intro.IntroRoute
import io.github.patrikstar.plaza.feature.auth.ui.newpassword.NewPasswordRoute
import io.github.patrikstar.plaza.feature.auth.ui.signin.SignInRoute
import io.github.patrikstar.plaza.feature.auth.ui.signup.SignUpRoute
import io.github.patrikstar.plaza.feature.auth.ui.verifycode.VerifyCodeRoute

/** Every `AuthRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.authEntries() {
    entry<AuthRoute.Intro> { IntroRoute() }
    entry<AuthRoute.SignIn> { SignInRoute() }
    entry<AuthRoute.SignUp> { SignUpRoute() }
    entry<AuthRoute.VerifyCode> { route -> VerifyCodeRoute(route.challengeId, route.purpose) }
    entry<AuthRoute.ForgotPassword> { route -> ForgotPasswordRoute(route) }
    entry<AuthRoute.NewPassword> { route -> NewPasswordRoute(route) }
    entry<AuthRoute.Account> { AccountRoute() }
    entry<AuthRoute.EditProfile> { route -> EditProfileRoute(route) }
    entry<AuthRoute.DeleteAccount> { DeleteAccountRoute() }
}
