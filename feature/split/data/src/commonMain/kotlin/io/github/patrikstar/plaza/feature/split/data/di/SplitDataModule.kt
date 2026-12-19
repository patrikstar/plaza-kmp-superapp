package io.github.patrikstar.plaza.feature.split.data.di

import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.data.GroupRepositoryExpensesSource
import io.github.patrikstar.plaza.feature.split.data.InMemoryGroupRepository
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/** `single` must come from `org.koin.plugin.module.dsl`: the classic one compiles too, but skips validation. */
public val splitDataModule: Module = module {
    single<InMemoryGroupRepository>() bind GroupRepository::class
    single<GroupRepositoryExpensesSource>() bind SplitExpensesSource::class
}
