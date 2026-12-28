package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServiceResponse
import io.github.patrikstar.plaza.server.common.inTransaction
import io.github.patrikstar.plaza.shared.kernel.Money
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import java.time.ZoneId
import java.util.UUID
import kotlinx.datetime.LocalDate
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/** @property chargeAt when to charge the card next, or to try again; `null` without a card. */
internal data class SubscriptionRecord(
    val id: UUID,
    val userId: UUID,
    val details: SubscriptionDetails,
    val chargeAt: Long? = null,
)

/** @property problem set unless it is paid. */
internal data class ChargeRecord(
    val subscriptionId: UUID,
    val dueOn: LocalDate,
    val status: String,
    val problem: String?,
    val firstTriedAt: Long,
)

internal class SubscriptionsStore(private val database: Database) {
    /** See [inTransaction]. */
    suspend fun <R> transaction(block: SubscriptionsRecords.() -> R): R =
        database.inTransaction { SubscriptionsRecords.block() }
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

    fun ownerOf(id: UUID): UUID? = Subscriptions.select(Subscriptions.userId)
        .where { Subscriptions.id eq id }
        .singleOrNull()?.get(Subscriptions.userId)

    /** Nobody else can change it until the transaction ends. */
    fun lock(id: UUID): SubscriptionRecord? =
        Subscriptions.selectAll().where { Subscriptions.id eq id }.forUpdate().singleOrNull()?.toSubscription()

    /** Every one that is charged to one of [cardIds]; nobody else can change them until the transaction ends. */
    fun lockPaidWith(cardIds: Collection<UUID>): List<SubscriptionRecord> = Subscriptions.selectAll()
        .where { Subscriptions.cardId inList cardIds }
        .orderBy(Subscriptions.id)
        .forUpdate()
        .map { it.toSubscription() }

    /** `false` if there is one with this id. */
    fun add(subscription: SubscriptionRecord): Boolean = Subscriptions.insertIgnore {
        it[id] = subscription.id
        it[userId] = subscription.userId
        it.write(subscription)
    }.insertedCount > 0

    fun update(subscription: SubscriptionRecord) {
        Subscriptions.update({ Subscriptions.id eq subscription.id }) { it.write(subscription) }
    }

    fun delete(id: UUID) {
        Subscriptions.deleteWhere { Subscriptions.id eq id }
    }

    /** Those whose time has come, the longest waiting first. */
    fun dueForCharge(now: Long, limit: Int): List<UUID> = Subscriptions.select(Subscriptions.id)
        .where { Subscriptions.chargeAt lessEq now }
        .orderBy(Subscriptions.chargeAt)
        .limit(limit)
        .map { it[Subscriptions.id] }

    /** By subscription. */
    fun lastCharges(subscriptionIds: Collection<UUID>): Map<UUID, ChargeRecord> = Charges.selectAll()
        .where { Charges.subscriptionId inList subscriptionIds }
        .orderBy(Charges.dueOn)
        .map { it.toCharge() }
        .associateBy { it.subscriptionId }

    fun chargeFor(subscriptionId: UUID, dueOn: LocalDate): ChargeRecord? = Charges.selectAll()
        .where { (Charges.subscriptionId eq subscriptionId) and (Charges.dueOn eq dueOn.toString()) }
        .singleOrNull()?.toCharge()

    fun saveCharge(charge: ChargeRecord) {
        Charges.upsert {
            it[subscriptionId] = charge.subscriptionId
            it[dueOn] = charge.dueOn.toString()
            it[status] = charge.status
            it[problem] = charge.problem
            it[firstTriedAt] = charge.firstTriedAt
        }
    }

    fun deleteUnpaidCharges(subscriptionId: UUID) {
        Charges.deleteWhere { (Charges.subscriptionId eq subscriptionId) and (status neq ChargeStatuses.PAID) }
    }

    private fun UpdateBuilder<*>.write(subscription: SubscriptionRecord) {
        val details = subscription.details
        this[Subscriptions.name] = details.name
        this[Subscriptions.amountMinor] = details.price.amountMinor
        this[Subscriptions.currencyCode] = details.price.currency.code
        this[Subscriptions.period] = details.period
        this[Subscriptions.firstOn] = details.firstOn.toString()
        this[Subscriptions.timeZone] = details.timeZone.id
        this[Subscriptions.category] = details.category
        this[Subscriptions.serviceId] = details.serviceId
        this[Subscriptions.cardId] = details.cardId
        this[Subscriptions.chargeAt] = subscription.chargeAt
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
            cardId = this[Subscriptions.cardId],
        ),
        chargeAt = this[Subscriptions.chargeAt],
    )

    private fun ResultRow.toCharge() = ChargeRecord(
        subscriptionId = this[Charges.subscriptionId],
        dueOn = LocalDate.parse(this[Charges.dueOn]),
        status = this[Charges.status],
        problem = this[Charges.problem],
        firstTriedAt = this[Charges.firstTriedAt],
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
    val cardId = javaUUID("card_id").nullable()
    val chargeAt = long("charge_at").nullable()
}

private object Charges : Table("subscriptions_charge") {
    val subscriptionId = javaUUID("subscription_id")
    val dueOn = text("due_on")
    val status = text("status")
    val problem = text("problem").nullable()
    val firstTriedAt = long("first_tried_at")
    override val primaryKey = PrimaryKey(subscriptionId, dueOn)
}
