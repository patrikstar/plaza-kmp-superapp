package io.github.patrikstar.plaza.feature.auth.data.di

import io.github.patrikstar.plaza.feature.auth.data.InMemoryAuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** `single` must come from `org.koin.plugin.module.dsl`: the classic one compiles too, but skips validation. */
public val authDataModule: Module = module {
    single<InMemoryAuthRepository>() bind AuthRepository::class
}
