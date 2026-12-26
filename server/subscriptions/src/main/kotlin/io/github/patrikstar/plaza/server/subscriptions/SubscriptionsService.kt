package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import java.util.UUID

/** What a user pays for (ADR-052). Every write can be repeated: an app that never got the answer sends it again. */
internal class SubscriptionsService(private val store: SubscriptionsStore, private val live: LiveConnections) {

    suspend fun mine(userId: UUID): SubscriptionsResponse =
        SubscriptionsResponse(store.transaction { subscriptionsOf(userId) }.map { it.toResponse() })

    suspend fun services(): ServicesResponse = ServicesResponse(store.transaction { services() })

    suspend fun save(userId: UUID, subscriptionId: String, request: SubscriptionRequest) {
        val subscription = SubscriptionRecord(uuid(subscriptionId), userId, request.validatedDetails())
        store.transaction {
            val serviceId = subscription.details.serviceId
            if (serviceId != null && !hasService(serviceId)) {
                throw validationFailed(listOf(FieldError("serviceId", ValidationCodes.INVALID_FORMAT)))
            }
            val owner = lockOwner(subscription.id)
            when (owner) {
                // Somebody took the id a moment ago.
                null -> if (!add(subscription)) throw idTaken()
                userId -> update(subscription)
                else -> throw idTaken()
            }
        }
        live.send(userId, SubscriptionsSignal.CHANGED)
    }

    /** Nothing to do for one that is gone already. */
    suspend fun remove(userId: UUID, subscriptionId: String) {
        val id = uuid(subscriptionId)
        store.transaction {
            val owner = lockOwner(id) ?: return@transaction
            if (owner != userId) throw notFound("This subscription")
            delete(id)
        }
        live.send(userId, SubscriptionsSignal.CHANGED)
    }
}

private fun SubscriptionRecord.toResponse() = SubscriptionResponse(
    id = id.toString(),
    name = details.name,
    amountMinor = details.price.amountMinor,
    currency = details.price.currency.code,
    period = details.period,
    firstOn = details.firstOn.toString(),
    category = details.category,
    serviceId = details.serviceId,
)

private fun idTaken() = conflict(ApiErrorCodes.VERSION_CONFLICT, "Another subscription has this id")
