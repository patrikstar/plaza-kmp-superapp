package io.github.patrikstar.plaza.server.delivery

import io.github.patrikstar.plaza.server.common.DeliveryService
import io.github.patrikstar.plaza.server.common.ParcelListener
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import java.security.SecureRandom
import java.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** @property stepTime how long a parcel takes for each part of its way: from the first locker, and to the last. */
class DeliveryConfig(val stepTime: Duration) {
    init {
        require(stepTime.isPositive()) { "A parcel can't move in $stepTime" }
    }
}

/** Needs a [Database] and a [DeliveryConfig] from the assembler, and a [Clock] from `server:auth`. */
val deliveryModule: Module = module {
    single<DeliveryStore> { create(::deliveryStore) }
    single<SimulatedDelivery> { create(::simulatedDelivery) } bind DeliveryService::class
}

/** Moves the parcels, and tells the [ParcelListener], which `server:marketplace` is. It has no routes of its own. */
fun Application.deliveryFeature() {
    val delivery = get<SimulatedDelivery>()
    val listener = get<ParcelListener>()
    val work = launch { moveParcels(delivery, listener) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun deliveryStore(database: Database) = DeliveryStore(database)

private fun simulatedDelivery(store: DeliveryStore, config: DeliveryConfig, clock: Clock) =
    SimulatedDelivery(store, config, clock, SecureRandom())
