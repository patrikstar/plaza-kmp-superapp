package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.network.di.networkModule
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.feature.auth.data.di.authDataModule
import io.github.patrikstar.plaza.feature.auth.presentation.di.authPresentationModule
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation
import io.github.patrikstar.plaza.feature.home.presentation.di.homePresentationModule
import io.github.patrikstar.plaza.feature.home.presentation.navigation.HomeRoute
import io.github.patrikstar.plaza.feature.rates.data.di.ratesDataModule
import io.github.patrikstar.plaza.feature.rates.presentation.di.ratesPresentationModule
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * [plazaModule] without the [Navigator]. Declared first: top-level properties initialize in file order, and
 * [plazaModule] reads this one.
 *
 * For the SwiftUI app, which brings its own start route until its sign-in screens exist (SwiftUI catch-up,
 * ROADMAP). Once they do, SwiftUI uses [plazaModule] and this can be inlined.
 */
public val plazaFeaturesModule: Module = module {
    includes(
        corePresentationModule,
        networkModule,
        authDataModule,
        authPresentationModule,
        homePresentationModule,
        ratesDataModule,
        ratesPresentationModule,
        splitDataModule,
        splitPresentationModule,
    )
    single<PostSignInNavigation> { create(::openHomeAfterSignIn) }
}

/**
 * Everything except what only an assembler knows (ADR-007 Amendment 2): a new feature module goes here once.
 * The app starts signed out, on sign-in (ADR-021).
 */
public val plazaModule: Module = module {
    includes(plazaFeaturesModule)
    single<Navigator> { create(::signInFirstNavigator) }
}

private fun signInFirstNavigator(): Navigator = Navigator(startRoute = AuthRoute.SignIn)

/** Sign-in leads to Home, the grid of mini-apps (ADR-022). */
private fun openHomeAfterSignIn(navigator: Navigator): PostSignInNavigation =
    PostSignInNavigation { navigator.replaceAll(listOf(HomeRoute.Home)) }
