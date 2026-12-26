package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsRules
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Subscriptions on the real server and PostgreSQL (ADR-052). Needs Docker. */
class SubscriptionsServerTest {

    @Test
    fun aSubscriptionIsAddedChangedAndRemoved() = bank { olena, taras ->
        val id = UUID.randomUUID().toString()
        repeat(2) { olena.subscribe(netflix.copy(name = " Netflix "), id).expect(HttpStatusCode.NoContent) }
        assertEquals(
            listOf(
                SubscriptionResponse(
                    id = id,
                    name = "Netflix",
                    amountMinor = 9_99,
                    currency = "EUR",
                    period = SubscriptionPeriods.MONTH,
                    firstOn = "2027-01-31",
                    category = SubscriptionCategories.ENTERTAINMENT,
                    serviceId = "netflix",
                ),
            ),
            olena.subscriptions(),
        )

        olena.subscribe(netflix.copy(amountMinor = 12_99, serviceId = null), id).expect(HttpStatusCode.NoContent)
        val changed = olena.subscriptions().single()
        assertEquals(12_99, changed.amountMinor)
        assertEquals(null, changed.serviceId)

        // Nobody else sees it, takes its id or removes it.
        assertEquals(emptyList(), taras.subscriptions())
        assertProblem(taras.subscribe(netflix, id), HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        assertProblem(taras.unsubscribe(id), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        repeat(2) { olena.unsubscribe(id).expect(HttpStatusCode.NoContent) }
        assertEquals(emptyList(), olena.subscriptions())
    }

    @Test
    fun everythingWrongIsNamed() = bank { olena, _ ->
        val wrong = SubscriptionRequest(
            name = " ",
            amountMinor = 0,
            currency = "GBP",
            period = "decade",
            firstOn = "2027-02-30",
            timeZone = "Europe/Atlantis",
            category = "pets",
        )
        assertEquals(
            mapOf("name" to ValidationCodes.REQUIRED) +
                listOf("amountMinor", "currency", "period", "firstOn", "timeZone", "category")
                    .associateWith { ValidationCodes.INVALID_FORMAT },
            olena.subscribe(wrong).fieldErrors(),
        )
        assertEquals(
            mapOf("name" to ValidationCodes.TOO_LONG, "firstOn" to ValidationCodes.INVALID_FORMAT),
            olena.subscribe(
                netflix.copy(name = "a".repeat(SubscriptionsRules.MAX_NAME_LENGTH + 1), firstOn = "1999-12-31"),
            ).fieldErrors(),
        )
        assertEquals(
            mapOf("serviceId" to ValidationCodes.INVALID_FORMAT),
            olena.subscribe(netflix.copy(serviceId = "no-such-service")).fieldErrors(),
        )
        assertEquals(emptyList(), olena.subscriptions())
    }

    @Test
    fun theCatalogueIsThere() = bank { olena, _ ->
        val services = olena.call(HttpMethod.Get, "$SUBSCRIPTIONS/services").read<ServicesResponse>().services

        assertTrue(services.size > 50, "Only ${services.size}")
        assertEquals("Netflix", services.single { it.id == "netflix" }.name)
        assertEquals(emptyList(), services.filter { it.category !in SubscriptionCategories.ALL })
    }

    @Test
    fun theUsersOtherDevicesAreTold() = bank { olena, _ ->
        val socket = olena.connect()
        socket.nextText() // Listening.
        val id = UUID.randomUUID().toString()
        olena.subscribe(netflix, id).expect(HttpStatusCode.NoContent)
        assertEquals(SubscriptionsSignal.CHANGED, socket.nextText())
        olena.unsubscribe(id).expect(HttpStatusCode.NoContent)
        assertEquals(SubscriptionsSignal.CHANGED, socket.nextText())
        socket.close()
    }
}

private const val SUBSCRIPTIONS = "/v1/subscriptions"

private val netflix = SubscriptionRequest(
    name = "Netflix",
    amountMinor = 9_99,
    currency = "EUR",
    period = SubscriptionPeriods.MONTH,
    firstOn = "2027-01-31",
    timeZone = "Europe/Kyiv",
    category = SubscriptionCategories.ENTERTAINMENT,
    serviceId = "netflix",
)

private suspend fun Person.subscriptions(): List<SubscriptionResponse> =
    call(HttpMethod.Get, SUBSCRIPTIONS).read<SubscriptionsResponse>().subscriptions

private suspend fun Person.subscribe(
    request: SubscriptionRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$SUBSCRIPTIONS/$id", request)

private suspend fun Person.unsubscribe(id: String): HttpResponse = call(HttpMethod.Delete, "$SUBSCRIPTIONS/$id")
