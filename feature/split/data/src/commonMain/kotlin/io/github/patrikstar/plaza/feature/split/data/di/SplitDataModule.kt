package io.github.patrikstar.plaza.feature.split.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.split.api.SplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.split.api.SplitExpensesSource
import io.github.patrikstar.plaza.feature.split.api.SplitPeopleSource
import io.github.patrikstar.plaza.feature.split.data.GroupRepositoryExpensesSource
import io.github.patrikstar.plaza.feature.split.data.KtorSplitServer
import io.github.patrikstar.plaza.feature.split.data.RoomGroupRepository
import io.github.patrikstar.plaza.feature.split.data.RoomSplitBankPaymentsSource
import io.github.patrikstar.plaza.feature.split.data.ServerJoinCodeRepository
import io.github.patrikstar.plaza.feature.split.data.ServerMembershipRepository
import io.github.patrikstar.plaza.feature.split.data.SplitBackground
import io.github.patrikstar.plaza.feature.split.data.SplitServer
import io.github.patrikstar.plaza.feature.split.data.SplitSync
import io.github.patrikstar.plaza.feature.split.data.SyncedRequests
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.JoinCodeRepository
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `SplitDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth. [SplitBackground] starts with the app: what was done offline is sent without
 * opening Split. `single` must come from `org.koin.plugin.module.dsl`: the classic one compiles too, but skips validation.
 */
public val splitDataModule: Module = module {
    single<SplitServer> { create(::splitServer) }
    single<SplitSync>()
    single<GroupRepository> { create(::roomGroupRepository) }
    single<SyncedRequests>()
    single<ServerJoinCodeRepository>() bind JoinCodeRepository::class
    single<ServerMembershipRepository>() bind MembershipRepository::class
    single<GroupRepositoryExpensesSource>() binds
        arrayOf(SplitExpensesSource::class, SplitPeopleSource::class)
    single<RoomSplitBankPaymentsSource>() bind SplitBankPaymentsSource::class
    single<SplitBackground>(createdAtStart = true) { create(::splitBackground) }
}

private fun splitServer(client: ServerClient, live: LiveConnection): SplitServer = KtorSplitServer(client, live)

/** Ids are random UUIDs (ADR-027): made offline, unique without asking anyone, kept by the server. */
private fun roomGroupRepository(dao: SplitDao, transactions: DatabaseTransactions, sync: SplitSync): GroupRepository =
    RoomGroupRepository(dao, transactions, sync, newId = { Uuid.random().toString() })

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun splitBackground(
    currentUser: CurrentUser,
    dao: SplitDao,
    server: SplitServer,
    sync: SplitSync,
): SplitBackground = SplitBackground(currentUser, dao, server, sync)
    .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
