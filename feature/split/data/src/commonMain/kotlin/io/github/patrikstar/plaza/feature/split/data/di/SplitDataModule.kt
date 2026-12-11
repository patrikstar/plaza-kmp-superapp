package io.github.patrikstar.plaza.feature.split.data.di

import io.github.patrikstar.plaza.feature.split.data.InMemoryGroupRepository
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

/**
 * Split data bindings. The implementation stays `internal`; other modules only ever resolve [GroupRepository].
 * Swapping in the Ktor/DB repository later = changing this one line.
 *
 * Import check: `single` must come from `org.koin.plugin.module.dsl` (Compiler Plugin DSL). The classic
 * `single { ... }` has the same name and compiles too — but skips compile-time validation.
 */
public val splitDataModule: Module = module {
    single<InMemoryGroupRepository>() bind GroupRepository::class
}
