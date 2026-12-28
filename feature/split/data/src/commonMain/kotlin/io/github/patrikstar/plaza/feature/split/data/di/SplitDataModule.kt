package io.github.patrikstar.plaza.feature.split.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitPeopleSource
import io.github.patrikstar.plaza.feature.split.data.GroupRepositoryExpensesSource
import io.github.patrikstar.plaza.feature.split.data.RoomGroupRepository
import io.github.patrikstar.plaza.feature.split.data.RoomSplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import kotlin.uuid.Uuid
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `SplitDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027). `single` must come
 * from `org.koin.plugin.module.dsl`: the classic one compiles too, but skips validation.
 */
public val splitDataModule: Module = module {
    single<GroupRepository> { create(::roomGroupRepository) }
    single<GroupRepositoryExpensesSource>() binds
        arrayOf(SplitExpensesSource::class, SplitPeopleSource::class)
    single<RoomSplitBankPaymentsSource>() bind SplitBankPaymentsSource::class
}

/** Ids are random UUIDs (ADR-027): made offline, unique without asking anyone, kept by the server later. */
private fun roomGroupRepository(dao: SplitDao, transactions: DatabaseTransactions): GroupRepository =
    RoomGroupRepository(dao, transactions, newId = { Uuid.random().toString() })
