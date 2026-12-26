package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderEnders
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.close
import java.sql.DriverManager
import java.util.UUID
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.testcontainers.postgresql.PostgreSQLContainer

/** Buying from another person with the money held in between (ADR-050), on the real server and PostgreSQL. Needs Docker. */
class OrdersServerTest {

    @Test
    fun theSellerIsPaidOnceTheBuyerHasTheThing() = bank { olena, taras ->
        val (bike, hers, his) = shop(olena, taras)
        val id = UUID.randomUUID().toString()
        repeat(2) { taras.buy(bike, his, olena, id).expect(HttpStatusCode.NoContent) }

        assertEquals(listOf(START, START - PRICE), listOf(olena.balance(), taras.balance()))
        assertEquals(PaymentStatuses.PENDING, taras.transfers().payments.single().status)
        val bought = taras.order()
        assertEquals(listOf(id, bike, "Bike"), listOf(bought.id, bought.listingId, bought.title))
        assertEquals(listOf(OrderStatuses.PAID, olena.id, "Olena Koval"), bought.whoAndWhere())
        assertEquals(false, bought.isMineToSell)
        assertIn(7, bought.deadline)
        val sold = olena.order()
        assertEquals(listOf(OrderStatuses.PAID, taras.id, "Taras Koval"), sold.whoAndWhere())
        assertEquals(true, sold.isMineToSell)
        // Nobody else can find it, but it is still there for the two.
        assertEquals(emptyList(), taras.search().listings)
        assertEquals(ListingStatuses.RESERVED, taras.listing(bike).read<ListingResponse>().status)
        assertEquals(ListingStatuses.RESERVED, olena.mine().single().status)

        // Not received before it was handed over, and only by its buyer.
        assertProblem(taras.step(id, "received"), HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ORDER_MOVED_ON)
        assertProblem(taras.step(id, "handed-over"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        repeat(2) { olena.step(id, "handed-over").expect(HttpStatusCode.NoContent) }
        assertIn(14, taras.order().deadline)
        assertProblem(olena.step(id, "received"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertProblem(taras.step(id, "cancelled"), HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ORDER_MOVED_ON)

        repeat(2) { taras.step(id, "received").expect(HttpStatusCode.NoContent) }
        assertEquals(listOf(START + PRICE, START - PRICE), listOf(olena.balance(), taras.balance()))
        assertEquals(PaymentStatuses.COMPLETED, taras.transfers().payments.single().status)
        val line = olena.changes().transactions.last()
        assertEquals(listOf(TransactionKinds.PAYMENT_IN, "Taras Koval"), listOf(line.kind, line.title))
        val over = olena.order()
        assertEquals(listOf(OrderStatuses.COMPLETED, OrderEnders.BUYER), listOf(over.status, over.endedBy))
        assertNull(over.deadline)
        assertEquals(ListingStatuses.SOLD, olena.mine().single().status)
        assertProblem(olena.step(id, "cancelled"), HttpStatusCode.Conflict, MarketplaceApiErrorCodes.ORDER_MOVED_ON)
        // It is about the order, not about the two people.
        val chats = taras.call(HttpMethod.Get, "/v1/chat/conversations").read<ConversationsResponse>()
        assertEquals(emptyList(), chats.conversations)

        // Taken off my list, but the buyer still sees what it was.
        olena.takeDown(bike).expect(HttpStatusCode.NoContent)
        assertEquals(emptyList(), olena.mine())
        taras.photo(assertNotNull(taras.order().coverPhotoId)).expect(HttpStatusCode.OK)
        assertProblem(olena.close(hers), HttpStatusCode.Conflict, AccountsApiErrorCodes.NOT_EMPTY)
    }

    @Test
    fun aCancelledPurchaseGivesTheMoneyBack() = bank { olena, taras ->
        val (bike, _, his) = shop(olena, taras)
        val first = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, first).expect(HttpStatusCode.NoContent)
        repeat(2) { taras.step(first, "cancelled").expect(HttpStatusCode.NoContent) }

        assertEquals(START, taras.balance())
        val payment = taras.transfers().payments.single()
        assertEquals(
            listOf(PaymentStatuses.REJECTED, PaymentResponse.REJECTION_RETURNED),
            listOf(payment.status, payment.rejection),
        )
        assertEquals(TransactionKinds.REFUND, taras.changes().transactions.last().kind)
        assertEquals(OrderEnders.BUYER, olena.order().endedBy)
        assertProblem(
            olena.step(first, "handed-over"),
            HttpStatusCode.Conflict,
            MarketplaceApiErrorCodes.ORDER_MOVED_ON,
        )

        // For sale again; now the seller changes their mind, although it is on its way.
        assertEquals(listOf(bike), taras.search().listings.map { it.id })
        val second = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, second).expect(HttpStatusCode.NoContent)
        olena.step(second, "handed-over").expect(HttpStatusCode.NoContent)
        olena.step(second, "cancelled").expect(HttpStatusCode.NoContent)
        assertEquals(listOf(START, START), listOf(olena.balance(), taras.balance()))
        assertEquals(listOf(second, first), taras.orders().map { it.id })
        assertEquals(OrderEnders.SELLER, taras.orders().first().endedBy)
    }

    @Test
    fun ofTwoBuyersAtOnceOneGetsIt() = bankWithDatabase { olena, taras, postgres ->
        val (bike, _, his) = shop(olena, taras)
        val marta = olena.signUp("Marta").also { postgres.confirmIdentity(it, "Marta") }
        val martas = marta.opened("Main", "UAH")

        val answers = coroutineScope {
            List(8) { n ->
                async { if (n % 2 == 0) taras.buy(bike, his, olena) else marta.buy(bike, martas, olena) }
            }.awaitAll()
        }

        assertEquals(1, answers.count { it.status == HttpStatusCode.NoContent })
        answers.filter { it.status != HttpStatusCode.NoContent }
            .forEach { assertProblem(it, HttpStatusCode.Conflict, TransfersApiErrorCodes.HOLD_REFUSED) }
        assertEquals(1, taras.orders().size + marta.orders().size)
        assertEquals(2 * START - PRICE, taras.balance() + marta.balance())
    }

    @Test
    fun nothingIsHeldForWhatIsNotOffered() = bank { olena, taras ->
        val (bike, hers, his) = shop(olena, taras)
        val refused = listOf(
            // The price has changed meanwhile, or nobody offers it.
            taras.pay(his, person(olena), PRICE - 1, heldFor = bike),
            taras.pay(his, person(olena), PRICE, heldFor = UUID.randomUUID().toString()),
            // Nobody gets a code for what can't be bought.
            taras.tryRequestCode(his, person(olena), PRICE - 1, UUID.randomUUID().toString(), heldFor = bike),
        )
        refused.forEach { assertProblem(it, HttpStatusCode.Conflict, TransfersApiErrorCodes.HOLD_REFUSED) }
        assertProblem(
            olena.pay(hers, person(olena), PRICE, heldFor = bike),
            HttpStatusCode.UnprocessableEntity,
            TransfersApiErrorCodes.SAME_ACCOUNT,
        )
        assertProblem(
            taras.pay(his, iban(GERMAN_IBAN), PRICE, heldFor = bike),
            HttpStatusCode.UnprocessableEntity,
            ApiErrorCodes.VALIDATION_FAILED,
        )
        assertEquals(emptyList(), taras.orders())
        assertEquals(START, taras.balance())
        assertEquals(listOf(bike), taras.search().listings.map { it.id })
    }

    @Test
    fun whatIsPaidForStaysAsItIs() = bank { olena, taras ->
        val (bike, hers, his) = shop(olena, taras)
        val id = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, id).expect(HttpStatusCode.NoContent)

        val photo = assertNotNull(olena.order().coverPhotoId)
        listOf(olena.publish(listing("Half a bike", listOf(photo)), bike), olena.takeDown(bike)).forEach {
            assertProblem(it, HttpStatusCode.Conflict, MarketplaceApiErrorCodes.LISTING_RESERVED)
        }
        // Empty, but money is on its way to it.
        val euro = olena.opened("Euro", "EUR")
        olena.close(euro).expect(HttpStatusCode.NoContent)
        listOf(olena.close(hers), taras.close(his)).forEach {
            assertProblem(it, HttpStatusCode.Conflict, AccountsApiErrorCodes.PAYMENT_PENDING)
        }
        listOf(olena, taras).forEach {
            assertProblem(it.deleteProfile(), HttpStatusCode.Conflict, ProfileApiErrorCodes.MONEY_HELD)
        }

        taras.step(id, "cancelled").expect(HttpStatusCode.NoContent)
        olena.deleteProfile().expect(HttpStatusCode.NoContent)
        assertEquals(emptyList(), taras.orders())
        assertEquals(START, taras.balance())
    }

    @Test
    fun nobodyWaitsForever() = bankWithDatabase { olena, taras, postgres ->
        val (bike, _, his) = shop(olena, taras)
        val forgotten = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, forgotten).expect(HttpStatusCode.NoContent)
        postgres.passDeadline(forgotten)
        assertEquals(OrderStatuses.CANCELLED to OrderEnders.DEADLINE, taras.ended(forgotten))
        assertEquals(START, taras.balance())

        val unconfirmed = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, unconfirmed).expect(HttpStatusCode.NoContent)
        olena.step(unconfirmed, "handed-over").expect(HttpStatusCode.NoContent)
        postgres.passDeadline(unconfirmed)
        assertEquals(OrderStatuses.COMPLETED to OrderEnders.DEADLINE, taras.ended(unconfirmed))
        assertEquals(listOf(START + PRICE, START - PRICE), listOf(olena.balance(), taras.balance()))
    }

    @Test
    fun bothHearOfEveryStep() = bank { olena, taras ->
        val (bike, _, his) = shop(olena, taras)
        val seller = olena.connect()
        val buyer = taras.connect()
        // Connected for sure once something has arrived.
        taras.pay(his, person(olena), 1_00).expect(HttpStatusCode.NoContent)
        seller.nextText()
        buyer.nextText()

        val id = UUID.randomUUID().toString()
        taras.buy(bike, his, olena, id).expect(HttpStatusCode.NoContent)
        listOf(seller, buyer).forEach { it.awaitChange() }
        olena.step(id, "handed-over").expect(HttpStatusCode.NoContent)
        listOf(seller, buyer).forEach { it.awaitChange() }
        taras.step(id, "received").expect(HttpStatusCode.NoContent)
        listOf(seller, buyer).forEach { it.awaitChange() }
        listOf(seller, buyer).forEach { it.close() }
    }
}

internal data class Shop(val listingId: String, val sellers: AccountResponse, val buyers: AccountResponse)

/** Both have an account, and [seller] offers a bike. */
internal suspend fun shop(seller: Person, buyer: Person): Shop {
    val sellers = seller.opened("Main", "UAH")
    val buyers = buyer.opened("Main", "UAH")
    val id = UUID.randomUUID().toString()
    seller.publish(listing("Bike", listOf(seller.uploadPhoto())), id).expect(HttpStatusCode.NoContent)
    return Shop(id, sellers, buyers)
}

internal suspend fun Person.buy(
    listingId: String,
    from: AccountResponse,
    seller: Person,
    id: String = UUID.randomUUID().toString(),
    lockerId: String? = null,
): HttpResponse = pay(from, person(seller), PRICE, id, heldFor = listingId, heldTerms = lockerId)

internal suspend fun Person.step(orderId: String, step: String): HttpResponse =
    call(HttpMethod.Put, "$ORDERS/$orderId/$step")

internal suspend fun Person.orders(): List<OrderResponse> =
    call(HttpMethod.Get, ORDERS).read<MyOrdersResponse>().orders

internal suspend fun Person.order(): OrderResponse = orders().single()

internal suspend fun Person.balance(): Long = changes().accounts.first().balanceMinor

private suspend fun Person.deleteProfile(): HttpResponse =
    call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD))

/** How the order [id] ended by itself. */
internal suspend fun Person.ended(id: String): Pair<String, String?> = withTimeout(20.seconds) {
    var order = orders().single { it.id == id }
    while (order.endedBy == null) {
        delay(100.milliseconds)
        order = orders().single { it.id == id }
    }
    order.status to order.endedBy
}

/** Other signals may come before it. */
internal suspend fun DefaultClientWebSocketSession.awaitChange() {
    while (nextText() != MarketplaceSignal.CHANGED) continue
}

private fun OrderResponse.whoAndWhere() = listOf(status, personId, personName)

internal fun assertIn(days: Int, deadline: Long?) {
    val left = assertNotNull(deadline) - System.currentTimeMillis()
    assertTrue(abs(left - days.days.inWholeMilliseconds) < 1.minutes.inWholeMilliseconds, "$left ms are left")
}

internal fun PostgreSQLContainer.passDeadline(orderId: String) {
    DriverManager.getConnection(jdbcUrl, username, password).use { connection ->
        connection.prepareStatement("UPDATE marketplace_order SET deadline = 1 WHERE id = ?::uuid").use { statement ->
            statement.setString(1, orderId)
            assertEquals(1, statement.executeUpdate())
        }
    }
}

private const val ORDERS = "/v1/marketplace/orders"
internal const val PRICE = 100_00L

/** What the bank gives with the first account. */
internal const val START = 50_000_00L
