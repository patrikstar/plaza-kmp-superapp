package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.ServiceResponse
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.shared.kernel.Money
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

internal data class SubscriptionRecord(val id: UUID, val userId: UUID, val details: SubscriptionDetails)

internal class SubscriptionsStore(private val database: Database) {
    /**
     * Runs [block] as one transaction: if it throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the
     * IO dispatcher and not on Ktor's threads.
     */
    suspend fun <R> transaction(block: SubscriptionsRecords.() -> R): R = withContext(Dispatchers.IO) {
        transaction(database) { SubscriptionsRecords.block() }
    }
}

/** Works inside a [SubscriptionsStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object SubscriptionsRecords {

    fun services(): List<ServiceResponse> = Services.selectAll().orderBy(Services.name).map {
        ServiceResponse(it[Services.id], it[Services.name], it[Services.category], it[Services.color])
    }

    fun hasService(id: String): Boolean = !Services.select(Services.id).where { Services.id eq id }.empty()

    fun subscriptionsOf(userId: UUID): List<SubscriptionRecord> = Subscriptions.selectAll()
        .where { Subscriptions.userId eq userId }
        .orderBy(Subscriptions.id)
        .map { it.toSubscription() }

    /** Whose the subscription is; nobody else can change it until the transaction ends. */
    fun lockOwner(id: UUID): UUID? = Subscriptions.select(Subscriptions.userId)
        .where { Subscriptions.id eq id }
        .forUpdate()
        .singleOrNull()?.get(Subscriptions.userId)

    /** `false` if there is one with this id. */
    fun add(subscription: SubscriptionRecord): Boolean = Subscriptions.insertIgnore {
        it[id] = subscription.id
        it[userId] = subscription.userId
        it.write(subscription.details)
    }.insertedCount > 0

    fun update(subscription: SubscriptionRecord) {
        Subscriptions.update({ Subscriptions.id eq subscription.id }) { it.write(subscription.details) }
    }

    fun delete(id: UUID) {
        Subscriptions.deleteWhere { Subscriptions.id eq id }
    }

    private fun UpdateBuilder<*>.write(details: SubscriptionDetails) {
        this[Subscriptions.name] = details.name
        this[Subscriptions.amountMinor] = details.price.amountMinor
        this[Subscriptions.currencyCode] = details.price.currency.code
        this[Subscriptions.period] = details.period
        this[Subscriptions.firstOn] = details.firstOn.toString()
        this[Subscriptions.timeZone] = details.timeZone.id
        this[Subscriptions.category] = details.category
        this[Subscriptions.serviceId] = details.serviceId
    }

    private fun ResultRow.toSubscription() = SubscriptionRecord(
        id = this[Subscriptions.id],
        userId = this[Subscriptions.userId],
        details = SubscriptionDetails(
            name = this[Subscriptions.name],
            price = Money(this[Subscriptions.amountMinor], bankCurrency(this[Subscriptions.currencyCode])),
            period = this[Subscriptions.period],
            firstOn = LocalDate.parse(this[Subscriptions.firstOn]),
            timeZone = ZoneId.of(this[Subscriptions.timeZone]),
            category = this[Subscriptions.category],
            serviceId = this[Subscriptions.serviceId],
        ),
    )
}

private object Services : Table("subscriptions_service") {
    val id = text("id")
    val name = text("name")
    val category = text("category")
    val color = text("color")
}

private object Subscriptions : Table("subscriptions_subscription") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val name = text("name")
    val amountMinor = long("amount_minor")
    val currencyCode = text("currency_code")
    val period = text("period")
    val firstOn = text("first_on")
    val timeZone = text("time_zone")
    val category = text("category")
    val serviceId = text("service_id").nullable()
}
