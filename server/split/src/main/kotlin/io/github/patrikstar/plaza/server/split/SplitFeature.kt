package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.server.common.DeletedProfilesListener
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs a [Database] and [LiveConnections] from the assembler, [UserDirectory] and [Clock] from `server:auth`, which gets the
 * [DeletedProfilesListener] from here.
 */
val splitModule: Module = module {
    single<SplitStore> { create(::splitStore) }
    single<SplitService> { create(::splitService) }
    single<DeletedProfilesInGroups>() bind DeletedProfilesListener::class
}

/** The routes of groups. Needs [splitLimits] installed. */
fun Application.splitFeature() {
    val split = get<SplitService>()
    routing { splitRoutes(split) }
}

private fun splitStore(database: Database) = SplitStore(database)

private fun splitService(store: SplitStore, users: UserDirectory, live: LiveConnections, clock: Clock) =
    SplitService(store, users, live, clock, SecureRandom())
