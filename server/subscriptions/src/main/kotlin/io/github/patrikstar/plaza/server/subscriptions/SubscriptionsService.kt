package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApiErrorCodes
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import java.time.Clock
import java.util.UUID

/** What a user pays for (ADR-052). Every write can be repeated: an app that never got the answer sends it again. */
internal class SubscriptionsService(
    private val store: SubscriptionsStore,
    private val ledger: Ledger,
    private val live: LiveConnections,
    private val clock: Clock,
) {

    suspend fun mine(userId: UUID): SubscriptionsResponse = store.transaction {
        val subscriptions = subscriptionsOf(userId)
        val charges = lastCharges(subscriptions.map { it.id })
        SubscriptionsResponse(subscriptions.map { it.toResponse(charges[it.id]) })
    }

    suspend fun services(): ServicesResponse = ServicesResponse(store.transaction { services() })

    suspend fun save(userId: UUID, subscriptionId: String, request: SubscriptionRequest) {
        val id = uuid(subscriptionId)
        val details = request.validatedDetails()
        store.transaction {
            val serviceId = details.serviceId
            if (serviceId != null && !hasService(serviceId)) {
                throw validationFailed(listOf(FieldError("serviceId", ValidationCodes.INVALID_FORMAT)))
            }
            requireUsableCard(userId, details)
            val saved = lock(id)
            if (saved != null && saved.userId != userId) throw idTaken()
            val subscription = SubscriptionRecord(id, userId, details, chargeAt(saved, details))
            if (saved != null) {
                update(subscription)
            } else if (!add(subscription)) {
                // Somebody took the id a moment ago.
                throw idTaken()
            }
        }
        live.send(userId, SubscriptionsSignal.CHANGED)
    }

    /** Nothing to do for one that is gone already. */
    suspend fun remove(userId: UUID, subscriptionId: String) {
        val id = uuid(subscriptionId)
        store.transaction {
            val owner = lock(id)?.userId ?: return@transaction
            if (owner != userId) throw notFound("This subscription")
            delete(id)
        }
        live.send(userId, SubscriptionsSignal.CHANGED)
    }

    /** A frozen one is fine: it may be unfrozen until the day comes. */
    private fun requireUsableCard(userId: UUID, details: SubscriptionDetails) {
        val account = ledger.findCard(details.cardId ?: return)?.account
        if (account?.userId != userId || account.currency != details.price.currency) {
            throw conflict(SubscriptionsApiErrorCodes.CARD_UNUSABLE, "This card can't pay for it")
        }
    }

    /**
     * When the card is charged next. Paying begins today and never makes up for earlier days, except for the one that is
     * being tried right now: that is tried again at once, as whoever changes something has probably fixed it.
     */
    private fun SubscriptionsRecords.chargeAt(saved: SubscriptionRecord?, details: SubscriptionDetails): Long? {
        val failed = saved?.let { lastCharges(listOf(it.id))[it.id] }?.takeIf { it.status == ChargeStatuses.FAILED }
        val isAsBefore = details.cardId != null && saved?.details?.hasSameDaysAs(details) == true && failed == null
        if (isAsBefore) return saved.chargeAt
        if (saved != null) deleteUnpaidCharges(saved.id)
        if (details.cardId == null) return null
        return details.dayBegins(details.nextOn(from = failed?.dueOn ?: details.dayAt(clock.instant())))
    }
}

private fun SubscriptionRecord.toResponse(charge: ChargeRecord?) = SubscriptionResponse(
    id = id.toString(),
    name = details.name,
    amountMinor = details.price.amountMinor,
    currency = details.price.currency.code,
    period = details.period,
    firstOn = details.firstOn.toString(),
    category = details.category,
    serviceId = details.serviceId,
    cardId = details.cardId?.toString(),
    charge = charge?.let { ChargeResponse(it.dueOn.toString(), it.status, it.problem) },
)

private fun idTaken() = conflict(ApiErrorCodes.VERSION_CONFLICT, "Another subscription has this id")
