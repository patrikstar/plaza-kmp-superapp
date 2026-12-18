package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Everything the app needs except what only an assembler knows (ADR-007 Amendment 2). Android, iOS-Compose and
 * SwiftUI start Koin with their own module (AppInfo) plus this one, so a new feature module is added here once.
 * The Koin Compiler Plugin follows `includes`, so each assembler's `startKoin` still validates the whole graph.
 */
public val plazaModule: Module = module {
    includes(corePresentationModule, splitDataModule, splitPresentationModule)
    single<Navigator> { create(::appNavigator) }
}

/** One app-wide back stack; Split's group list is the start screen until the shell (tabs) exists (ADR-016). */
private fun appNavigator(): Navigator = Navigator(startRoute = SplitRoute.Groups)
