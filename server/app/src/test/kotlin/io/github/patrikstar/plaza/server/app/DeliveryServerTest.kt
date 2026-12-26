package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.websocket.close
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.testcontainers.postgresql.PostgreSQLContainer

/** A purchase sent from locker to locker (ADR-051), on the real server and PostgreSQL. Needs Docker. */
class DeliveryServerTest {

    @Test
    fun lockersAreFoundByCityAndStreetInAnyLanguage() = bank { olena, _ ->
        suspend fun find(text: String) = olena.call(
            HttpMethod.Get,
            "/v1/marketplace/lockers?q=${text.encodeURLParameter()}",
        ).read<LockersResponse>().lockers

        val all = olena.call(HttpMethod.Get, "/v1/marketplace/lockers").read<LockersResponse>().lockers
        assertTrue(all.size > 30)
        assertEquals(all.map { it.city }.sorted().distinct(), all.map { it.city }.distinct())
        assertEquals(listOf("Lviv"), find("ЛЬВІВ").map { it.city }.distinct())
        assertEquals(find("Kraków"), find("krakow"))
        assertEquals(listOf("LVI03"), find("naukova, lviv").map { it.id })
        assertEquals(listOf("WAW01"), find("waw01").map { it.id })
        assertEquals(emptyList(), find("%"))
    }

    @Test
    fun theTimeToConfirmBeginsWhenTheBuyerHasTakenItOut() = bank { olena, taras ->
        val (bike, _, his) = shop(olena, taras)
        val id = UUID.randomUUID().toString()
        repeat(2) { taras.buy(bike, his, olena, id, LOCKER).expect(HttpStatusCode.NoContent) }
        // The same payment, but to somewhere else.
        assertProblem(
            taras.buy(bike, his, olena, id, "LVI02"),
            HttpStatusCode.Conflict,
            TransfersApiErrorCodes.IDEMPOTENCY_CONFLICT,
        )
        val announced = taras.parcel()
        assertEquals(ParcelStatuses.ANNOUNCED to LOCKER, announced.status to announced.locker.id)
        assertEquals(announced, olena.parcel())
        assertMovedOn(taras.step(id, "collected"))
        assertProblem(taras.step(id, "handed-over"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        repeat(2) { olena.step(id, "handed-over").expect(HttpStatusCode.NoContent) }
        assertEquals(OrderStatuses.SHIPPED, taras.order().status)
        assertNotNull(taras.parcel().acceptedAt)
        // What the seller says isn't enough any more, and neither of them can stop the parcel.
        assertMovedOn(taras.step(id, "received"))
        listOf(olena, taras).forEach { assertMovedOn(it.step(id, "cancelled")) }

        val ready = taras.parcelOnce(ParcelStatuses.READY)
        assertNotNull(ready.sentAt)
        assertNotNull(ready.readyAt)
        assertIn(3, ready.collectBy)
        assertEquals(OrderStatuses.SHIPPED, taras.order().status)
        assertProblem(olena.step(id, "collected"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { taras.step(id, "collected").expect(HttpStatusCode.NoContent) }

        val collected = taras.order()
        assertEquals(OrderStatuses.HANDED_OVER, collected.status)
        assertEquals(ParcelStatuses.COLLECTED, collected.parcel?.status)
        assertNull(collected.parcel?.collectBy)
        assertIn(3, collected.deadline)
        assertEquals(START, olena.balance())
        taras.step(id, "received").expect(HttpStatusCode.NoContent)
        assertEquals(listOf(START + PRICE, START - PRICE), listOf(olena.balance(), taras.balance()))
    }

    @Test
    fun whatNobodyCollectsGoesBackAndSoDoesTheMoney() = bankWithDatabase { olena, taras, postgres ->
        val (bike, _, his) = shop(olena, taras)
        val id = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, id, LOCKER).expect(HttpStatusCode.NoContent)
        olena.step(id, "handed-over").expect(HttpStatusCode.NoContent)
        taras.parcelOnce(ParcelStatuses.READY)
        postgres.update("UPDATE delivery_parcel SET moves_at = 1 WHERE id = '$id'")

        assertEquals(OrderStatuses.CANCELLED to OrderEnders.DELIVERY, taras.ended(id))
        assertEquals(ParcelStatuses.RETURNED, taras.parcel().status)
        assertMovedOn(taras.step(id, "collected"))
        assertEquals(START, taras.balance())
        assertEquals(ListingStatuses.ACTIVE, olena.mine().single().status)
    }

    @Test
    fun aParcelNobodyHandedInIsCancelledWithItsOrder() = bankWithDatabase { olena, taras, postgres ->
        val (bike, _, his) = shop(olena, taras)
        val first = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, first, LOCKER).expect(HttpStatusCode.NoContent)
        taras.step(first, "cancelled").expect(HttpStatusCode.NoContent)
        assertEquals(ParcelStatuses.CANCELLED, taras.parcel().status)
        assertMovedOn(olena.step(first, "handed-over"))

        val second = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, second, LOCKER).expect(HttpStatusCode.NoContent)
        postgres.passDeadline(second)
        assertEquals(OrderStatuses.CANCELLED to OrderEnders.DEADLINE, taras.ended(second))
        assertEquals(START, taras.balance())
    }

    @Test
    fun nothingIsSentToALockerThatIsNotThere() = bank { olena, taras ->
        val (bike, _, his) = shop(olena, taras)

        assertProblem(
            taras.buy(bike, his, olena, lockerId = "LVI99"),
            HttpStatusCode.Conflict,
            TransfersApiErrorCodes.HOLD_REFUSED,
        )
        assertProblem(
            taras.pay(his, person(olena), PRICE, heldTerms = LOCKER),
            HttpStatusCode.UnprocessableEntity,
            ApiErrorCodes.VALIDATION_FAILED,
        )
        assertEquals(START, taras.balance())
        assertEquals(ListingStatuses.ACTIVE, olena.mine().single().status)
    }

    @Test
    fun bothHearWhereTheParcelIs() = bank { olena, taras ->
        val (bike, _, his) = shop(olena, taras)
        val id = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, id, LOCKER).expect(HttpStatusCode.NoContent)
        olena.step(id, "handed-over").expect(HttpStatusCode.NoContent)
        val seller = olena.connect()
        val buyer = taras.connect()

        // On its way, and ready.
        listOf(seller, buyer).forEach { person -> withTimeout(20.seconds) { person.awaitChange() } }
        taras.parcelOnce(ParcelStatuses.READY)
        listOf(seller, buyer).forEach { it.close() }
    }
}

private suspend fun Person.parcel(): ParcelResponse = assertNotNull(orders().first().parcel)

private suspend fun Person.parcelOnce(status: String): ParcelResponse = withTimeout(20.seconds) {
    var parcel = parcel()
    while (parcel.status != status) {
        delay(100.milliseconds)
        parcel = parcel()
    }
    parcel
}

private suspend fun assertMovedOn(response: HttpResponse) =
    assertProblem(response, HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ORDER_MOVED_ON)

private fun PostgreSQLContainer.update(sql: String) {
    DriverManager.getConnection(jdbcUrl, username, password).use { connection ->
        connection.createStatement().use { assertEquals(1, it.executeUpdate(sql)) }
    }
}

private const val LOCKER = "LVI01"
