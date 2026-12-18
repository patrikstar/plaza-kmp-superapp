package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** Everything except what only an assembler knows (ADR-007 Amendment 2): a new feature module goes here once. */
public val plazaModule: Module = module {
    includes(corePresentationModule, splitDataModule, splitPresentationModule)
    single<Navigator> { create(::appNavigator) }
}

private fun appNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)
