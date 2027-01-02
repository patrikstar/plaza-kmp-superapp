package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.serverHttpClient
import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApi
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.accounts.contract.SavingsRatesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse as ChatChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApi
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.KycApi
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationRequest
import io.github.patrikstar.plaza.feature.loans.contract.LoanApplicationStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanEmployments
import io.github.patrikstar.plaza.feature.loans.contract.LoanPaymentStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanStatuses
import io.github.patrikstar.plaza.feature.loans.contract.LoanTermsResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansApi
import io.github.patrikstar.plaza.feature.loans.contract.LoansResponse
import io.github.patrikstar.plaza.feature.loans.contract.LoansSignal
import io.github.patrikstar.plaza.feature.loans.contract.RepayLoanRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceSignal
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApi
import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupsResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationRequest
import io.github.patrikstar.plaza.feature.split.contract.InvitationsResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinedGroupResponse
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.RemovedShares
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SplitApi
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.github.patrikstar.plaza.feature.subscriptions.contract.BillingSchedule
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeProblems
import io.github.patrikstar.plaza.feature.subscriptions.contract.ChargeStatuses
import io.github.patrikstar.plaza.feature.subscriptions.contract.ServicesResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionCategories
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionPeriods
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionRequest
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApi
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsResponse
import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsSignal
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses as TicketStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApi
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RateResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApi
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersSignal
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.patch
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Through the HTTP client that the app uses, so the routes and the JSON are checked too. */
@OptIn(ExperimentalCoroutinesApi::class)
class InAppDemoServerTest {

    private val now = Instant.parse("2026-12-22T15:00:00Z")

    @Test
    fun aTicketIsHeldPaidAndGivenBack() = runTest {
        val demo = Fixture(now)
        val cities = demo.http.get(TicketsApi.Cities()).body<CitiesResponse>().cities.map { it.id }
        assertContains(cities, "KYI")
        val offer = demo.trains("KYI", "LVI", "2026-12-24").first()
        val eventId = offer.event.id
        val plan = demo.http.get(TicketsApi.Plan(offer.event.planId)).body<PlanResponse>()
        val places = plan.sections.flatMap { section ->
            plan.layouts.single { it.id == section.layoutId }.seats.map { section.seatId(it) }
        }
        val taken = demo.takenSeats(eventId)
        assertEquals(places.size, taken.size + offer.classes.sumOf { it.free })
        val seats = (places - taken.toSet()).take(2)

        demo.hold("busy", eventId, taken.take(1)).let { assertContains(it, TicketsApiErrorCodes.SEATS_TAKEN) }
        demo.http.put(TicketsApi.Order("mine")) { setBody(HoldRequest(eventId, seats)) }.body<OrderResponse>().let {
            assertEquals(TicketStatuses.HELD to 600L, it.status to it.secondsLeft)
        }
        assertTrue(demo.takenSeats(eventId).containsAll(seats))

        val card = demo.bank().cards.first()
        demo.http.put(TicketsApi.Order.Paid(TicketsApi.Order("mine"))) { setBody(PayRequest(card.id)) }
        val paid = demo.ticketOrders().single { it.id == "mine" }
        assertEquals(TicketStatuses.PAID, paid.status)
        assertEquals(2, paid.tickets.mapNotNull { it.code }.toSet().size)
        val line = demo.bank().transactions.last()
        assertEquals(
            listOf<Any?>(-paid.totalMinor, card.id, "transport"),
            listOf(line.amountMinor, line.cardId, line.categoryKey),
        )

        demo.http.put(TicketsApi.Order.Refunded(TicketsApi.Order("mine")))
        assertEquals(TicketStatuses.REFUNDED, demo.ticketOrders().single { it.id == "mine" }.status)
        assertEquals(paid.totalMinor, demo.bank().transactions.last().amountMinor)
        assertFalse(demo.takenSeats(eventId).containsAll(seats))
    }

    @Test
    fun aFilmIsPaidForAsEntertainment() = runTest {
        val demo = Fixture(now)
        val answer = demo.http.get(TicketsApi.Films()).body<FilmsResponse>()
        answer.films.forEach { assertTrue(demo.showings(it.id, "2026-12-23").isNotEmpty(), it.id) }

        // It is 17:00 in Kyiv.
        assertEquals(listOf("19:40"), demo.showings("quiet-orbit", "2026-12-22").map { it.startsIn("Europe/Kyiv") })
        val showing = demo.showings("quiet-orbit", "2026-12-23").last()
        val seat = (1..16).map { "1-5-$it" }.first { it !in demo.takenSeats(showing.event.id) }
        demo.hold("mine", showing.event.id, listOf(seat))
        demo.http.put(TicketsApi.Order.Paid(TicketsApi.Order("mine"))) {
            setBody(PayRequest(demo.bank().cards.first().id))
        }

        val paid = demo.ticketOrders().single { it.id == "mine" }
        assertEquals("1" to "5", paid.tickets.single().let { it.section to it.row })
        val line = demo.bank().transactions.last()
        assertEquals("Quiet Orbit" to "entertainment", line.title to line.categoryKey)
    }

    private fun OfferResponse.startsIn(timeZone: String): String =
        "${Instant.fromEpochMilliseconds(event.startsAt).toLocalDateTime(TimeZoneContext.System.get(timeZone)).time}"

    @Test
    fun seatsAreFreeAgainWhenNobodyPays() = runTest {
        val demo = Fixture(now)
        val offer = demo.trains("KYI", "LVI", "2026-12-24").last()
        val seat = (1..36).map { "1-$it" }.first { it !in demo.takenSeats(offer.event.id) }
        demo.hold("mine", offer.event.id, listOf(seat))
        assertTrue(demo.ticketOrders().any { it.id == "mine" })

        repeat(10) { demo.passAMinute() }

        assertFalse(demo.ticketOrders().any { it.id == "mine" })
        demo.hold("other", offer.event.id, listOf("no such seat")).let { assertContains(it, "not_found") }
    }

    @Test
    fun passengersMoveWhileTheAppLooks() = runTest {
        val demo = Fixture(now)
        val eventId = demo.trains("LVI", "ODE", "2026-12-25").single().event.id
        demo.passAMinute()
        assertFalse(TicketsSignal.seatsChanged(eventId) in demo.received(), "Nobody looks yet")

        val before = demo.takenSeats(eventId)
        demo.passAMinute()
        assertTrue(TicketsSignal.seatsChanged(eventId) in demo.received())
        assertTrue(before.toSet() != demo.takenSeats(eventId).toSet())

        repeat(11) { demo.passAMinute() }
        demo.received()
        demo.passAMinute()
        assertFalse(TicketsSignal.seatsChanged(eventId) in demo.received(), "Nobody looks any more")
    }

    @Test
    fun theDemoHasTicketsToComeAndATripThatWas() = runTest {
        val demo = Fixture(now)
        val (past, coming) = demo.ticketOrders().partition { it.event.startsAt < now.toEpochMilliseconds() }
        assertEquals(listOf(1, 2), listOf(past.size, coming.size))
        assertEquals(setOf(EventKinds.TRAIN, EventKinds.FILM), coming.map { it.event.kind }.toSet())

        val titles = demo.bank().transactions.map { it.title }
        assertTrue(titles.containsAll((past + coming).map { it.event.title }))
        demo.refusal(past.single().id).let { assertContains(it, TicketsApiErrorCodes.EVENT_STARTED) }
    }

    private class Fixture(now: Instant) {
        /** A clock of its own: `runTest` skips every delay while it waits for the HTTP client. */
        private val events = TestScope()
        val server = InAppDemoServer(
            scope = events.backgroundScope,
            photos = { it.encodeToByteArray() },
            clock = object : Clock {
                override fun now() = now
            },
            timeZone = { TimeZone.UTC },
        )
        val http = serverHttpClient(server.engine, ServerAddress("http://localhost:8080"))
        private val signals = Channel<String>(Channel.UNLIMITED)

        init {
            events.backgroundScope.launch { server.live.open(Channel()) { signals.send(it) } }
            events.runCurrent()
        }

        fun passAMinute() {
            events.advanceTimeBy(1.minutes)
            events.runCurrent()
        }

        fun received(): List<String> = generateSequence { signals.tryReceive().getOrNull() }.toList()

        suspend fun bank(after: Long = 0): AccountChangesResponse = http.get(AccountsApi.Changes(after)).body()

        suspend fun loans(): LoansResponse = http.get(LoansApi()).body()

        suspend fun trains(from: String, to: String, day: String): List<OfferResponse> =
            http.get(TicketsApi.Trains(from, to, day)).body<TrainsResponse>().trains

        suspend fun showings(filmId: String, day: String): List<OfferResponse> =
            http.get(TicketsApi.Showings(filmId, day)).body<ShowingsResponse>().showings

        suspend fun takenSeats(eventId: String): List<String> =
            http.get(TicketsApi.TakenSeats(eventId)).body<TakenSeatsResponse>().seatIds

        suspend fun ticketOrders(): List<OrderResponse> = http.get(TicketsApi.Orders()).body<OrdersResponse>().orders

        /** The answer's text, also when it is a refusal. */
        suspend fun hold(id: String, eventId: String, seatIds: List<String>): String = answerOf {
            http.put(TicketsApi.Order(id)) { setBody(HoldRequest(eventId, seatIds)) }
        }

        /** Why the tickets can't be given back. */
        suspend fun refusal(orderId: String): String =
            answerOf { http.put(TicketsApi.Order.Refunded(TicketsApi.Order(orderId))) }

        private suspend fun answerOf(request: suspend () -> HttpResponse): String = try {
            request().bodyAsText()
        } catch (refused: ResponseException) {
            refused.response.bodyAsText()
        }

        suspend fun transfers(after: Long = 0): TransferChangesResponse = http.get(TransfersApi.Changes(after)).body()

        suspend fun personTransfer(id: String) = transfers().personTransfers.single { it.id == id }

        suspend fun chats() = http.get(ChatApi.Conversations()).body<ConversationsResponse>().conversations

        suspend fun messages(id: String): List<MessageResponse> =
            http.get(ChatApi.Conversation.Changes(ChatApi.Conversation(id), after = 0))
                .body<ChatChangesResponse>().messages

        suspend fun pay(id: String, amountMinor: Long, to: RecipientResponse) =
            pay(id, PaymentRequest(bank().accounts.first().id, to.name, to.account, amountMinor))

        suspend fun pay(id: String, request: PaymentRequest) =
            http.put(TransfersApi.Payment(id)) { setBody(request) }
    }

    private fun demo(test: suspend (Fixture) -> Unit) = runTest { test(Fixture(now)) }

    @Test
    fun subscriptionsCanBeChanged() = demo { fixture ->
        suspend fun mine() = fixture.http.get(SubscriptionsApi()).body<SubscriptionsResponse>().subscriptions
        val services = fixture.http.get(SubscriptionsApi.Services()).body<ServicesResponse>().services
        val today = now.toLocalDateTime(TimeZone.UTC).date

        assertTrue(mine().all { it.serviceId == null || services.any { service -> service.id == it.serviceId } })
        val next = mine().map { BillingSchedule.nextOn(LocalDate.parse(it.firstOn), it.period, from = today) }
        assertTrue(today.plus(1, DateTimeUnit.DAY) in next, "One is due tomorrow")

        val request = SubscriptionRequest(
            name = "Cloud",
            amountMinor = 2_99,
            currency = "EUR",
            period = SubscriptionPeriods.MONTH,
            firstOn = today.toString(),
            timeZone = "UTC",
            category = SubscriptionCategories.OTHER,
        )
        fixture.received()
        fixture.http.put(SubscriptionsApi.Subscription("mine")) { setBody(request) }
        fixture.passAMinute()
        assertEquals("Cloud", mine().single { it.id == "mine" }.name)
        assertTrue(SubscriptionsSignal.CHANGED in fixture.received())

        fixture.http.delete(SubscriptionsApi.Subscription("mine"))
        assertTrue(mine().none { it.id == "mine" })
        fixture.server.restart()
        assertEquals(5, mine().size)
    }

    @Test
    fun theLoanOnScheduleCanBePaidOff() = demo { fixture ->
        val loan = fixture.loans().loans.single()
        val account = fixture.bank().accounts.first { it.currency == loan.currency }
        assertEquals(LoanStatuses.ACTIVE, loan.status)
        assertEquals(3, loan.payments.count { it.status == LoanPaymentStatuses.PAID })
        val lines = fixture.bank().transactions
        assertEquals(1, lines.count { it.kind == TransactionKinds.LOAN_PAYOUT })
        assertEquals(3, lines.count { it.kind == TransactionKinds.LOAN_PAYMENT })

        assertFailsWith<ResponseException> { fixture.http.put(AccountsApi.AccountClosed(account.id)) }
        assertFailsWith<ResponseException> {
            fixture.http.put(LoansApi.Repaid(loan.id)) { setBody(RepayLoanRequest(loan.payoffMinor - 1)) }
        }
        repeat(2) {
            fixture.http.put(LoansApi.Repaid(loan.id)) { setBody(RepayLoanRequest(loan.payoffMinor)) }
        }
        assertEquals(LoanStatuses.REPAID, fixture.loans().loans.single().status)
        val left = fixture.bank().accounts.first { it.id == account.id }.balanceMinor
        assertEquals(account.balanceMinor - loan.payoffMinor, left)
    }

    @Test
    fun theBankAnswersAnApplication() = demo { fixture ->
        suspend fun apply(id: String, currency: String, amountMinor: Long, employment: String): String {
            fixture.http.put(LoansApi.Application(id)) {
                setBody(LoanApplicationRequest(currency, amountMinor, 12, incomeMinor = 1_000_00, employment))
            }
            assertEquals(LoanApplicationStatuses.PENDING, fixture.loans().applications.single { it.id == id }.status)
            fixture.passAMinute()
            assertTrue(LoansSignal.CHANGED in fixture.received())
            return fixture.loans().applications.single { it.id == id }.status
        }
        assertEquals(
            listOf("UAH", "EUR", "USD"),
            fixture.http.get(LoansApi.Terms()).body<LoanTermsResponse>().terms.map { it.currency },
        )
        assertFailsWith<ResponseException> { apply("uah", "UAH", 5_000_00, LoanEmployments.EMPLOYED) }
        assertEquals(LoanApplicationStatuses.REJECTED, apply("no", "EUR", 1_000_00, LoanEmployments.NOT_WORKING))
        assertEquals(LoanApplicationStatuses.APPROVED, apply("yes", "EUR", 1_000_00, LoanEmployments.EMPLOYED))
        assertEquals(LoanApplicationStatuses.OFFERED, apply("less", "USD", 20_000_00, LoanEmployments.EMPLOYED))

        val offer = checkNotNull(fixture.loans().applications.single { it.id == "less" }.offerMinor)
        fixture.http.put(LoansApi.OfferAccepted("less"))
        assertEquals(offer, fixture.loans().loans.single { it.id == "less" }.amountMinor)
        assertFailsWith<ResponseException> { fixture.http.put(LoansApi.OfferDeclined("less")) }
        val payouts = fixture.bank().transactions.filter { it.kind == TransactionKinds.LOAN_PAYOUT }
        assertEquals(setOf(60_000_00, 1_000_00, offer), payouts.map { it.amountMinor }.toSet())
    }

    @Test
    fun aClosedCardLeavesItsSubscriptionsWithoutOne() = demo { fixture ->
        suspend fun mine() = fixture.http.get(SubscriptionsApi()).body<SubscriptionsResponse>().subscriptions
        val paid = mine().first { it.cardId != null }

        repeat(2) { fixture.http.put(AccountsApi.CardClosed(paid.cardId!!)) }

        assertNotNull(fixture.bank().cards.single { it.id == paid.cardId }.closedAt)
        val left = mine().single { it.id == paid.id }
        assertEquals(null to ChargeProblems.CARD_GONE, left.cardId to left.charge?.problem)
        fixture.passAMinute()
        assertTrue(fixture.received().containsAll(listOf(AccountsSignal.CHANGED, SubscriptionsSignal.CHANGED)))
    }

    @Test
    fun aCardPaysForASubscriptionDueToday() = demo { fixture ->
        val bank = fixture.bank()
        val account = bank.accounts.first()
        val request = SubscriptionRequest(
            name = "Pool",
            amountMinor = 100_00,
            currency = account.currency,
            period = SubscriptionPeriods.MONTH,
            firstOn = now.toLocalDateTime(TimeZone.UTC).date.toString(),
            timeZone = "UTC",
            category = SubscriptionCategories.HEALTH,
            cardId = bank.cards.first { it.accountId == account.id }.id,
        )
        assertFailsWith<ResponseException> {
            fixture.http.put(SubscriptionsApi.Subscription("pool")) { setBody(request.copy(currency = "EUR")) }
        }

        repeat(2) {
            fixture.http.put(SubscriptionsApi.Subscription("pool")) { setBody(request) }
            fixture.passAMinute()
        }
        assertEquals(account.balanceMinor - 100_00, fixture.bank().accounts.first().balanceMinor)
        val charge = fixture.http.get(SubscriptionsApi()).body<SubscriptionsResponse>()
            .subscriptions.single { it.id == "pool" }.charge
        assertEquals(ChargeStatuses.PAID, charge?.status)
    }

    @Test
    fun theBankHasAStoryThatEndsNow() = demo { fixture ->
        val bank = fixture.bank()

        val (current, savings) = bank.accounts.partition { it.kind == AccountKinds.CURRENT }
        assertEquals(listOf("UAH", "EUR", "USD"), current.map { it.currency })
        assertEquals(current.map { it.id }, bank.cards.map { it.accountId })
        assertEquals(1000, savings.single().rateBasisPoints)
        assertTrue(bank.transactions.count { it.kind == TransactionKinds.INTEREST } >= 2)
        assertTrue(bank.transactions.size > 100)
        assertTrue(bank.transactions.all { it.occurredAt <= now.toEpochMilliseconds() })
        assertTrue(bank.transactions.any { it.kind == TransactionKinds.CARD_PAYMENT && it.categoryKey == "groceries" })
        for (account in bank.accounts) {
            val lines = bank.transactions.filter { it.accountId == account.id }.sortedBy { it.occurredAt }
            val balances = lines.runningFold(0L) { sum, line -> sum + line.amountMinor }
            assertTrue(balances.all { it >= 0 }, "${account.name} was below zero")
            assertEquals(account.balanceMinor, balances.last())
        }
        assertEquals(emptyList(), fixture.bank(after = bank.version).transactions)
    }

    @Test
    fun aPaymentIsPendingAndThenSettled() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, fixture.transfers().recipients.first())
        fixture.pay("payment-1", 100_00, fixture.transfers().recipients.first())

        val sent = fixture.bank(before.version)
        assertEquals(PaymentStatuses.PENDING, sent.transactions.single().status)
        assertEquals(before.accounts.first().balanceMinor - 100_00, sent.accounts.first().balanceMinor)

        fixture.passAMinute()
        assertEquals(PaymentStatuses.COMPLETED, fixture.bank(sent.version).transactions.single().status)
        val payment = fixture.transfers().payments.single { it.id == "payment-1" }
        assertEquals(PaymentStatuses.COMPLETED, payment.status)
        val signals = fixture.received()
        assertContains(signals, AccountsSignal.CHANGED)
        assertContains(signals, TransfersSignal.CHANGED)
    }

    @Test
    fun aPaymentToAClosedAccountComesBack() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, fixture.transfers().recipients.last())
        fixture.passAMinute()

        val after = fixture.bank(before.version)
        assertEquals(
            setOf(TransactionKinds.PAYMENT_OUT, TransactionKinds.REFUND),
            after.transactions.map { it.kind }.toSet(),
        )
        assertEquals(before.accounts.first().balanceMinor, after.accounts.first().balanceMinor)
    }

    @Test
    fun onlyThePhoneOfTheProfileChanges() = demo { fixture ->
        suspend fun profile() = fixture.http.get(ProfileApi()).body<ProfileResponse>()
        val before = profile()
        assertEquals("UA" to listOf(ProfileFields.PHONE), before.country to before.editable)

        fixture.http.patch(ProfileApi()) { setBody(UpdateProfileRequest(phone = "+4915123456789")) }
        assertEquals("+4915123456789", profile().phone)

        for (refused in listOf(UpdateProfileRequest(country = "DE"), UpdateProfileRequest(phone = "123"))) {
            assertFailsWith<ResponseException> { fixture.http.patch(ProfileApi()) { setBody(refused) } }
        }
        fixture.server.restart()
        assertEquals(before.phone, profile().phone)
    }

    @Test
    fun moneyIsConvertedBetweenAccountsAndCardsFreeze() = demo { fixture ->
        val before = fixture.bank()
        val (hryvnias, euros) = before.accounts
        val rate = fixture.http.get(TransfersApi.Rate("EUR", "UAH")).body<RateResponse>().rate
        fixture.http.put(TransfersApi.Own("transfer-1")) {
            setBody(OwnTransferRequest(euros.id, hryvnias.id, 10_00, rate))
        }
        fixture.http.put(AccountsApi.CardFrozen(before.cards.first().id)) {
            setBody(CardFrozenRequest(isFrozen = true))
        }

        val after = fixture.bank(before.version)
        assertEquals(listOf(-10_00L, 485_00L), after.transactions.map { it.amountMinor })
        assertTrue(after.cards.first().isFrozen)
    }

    @Test
    fun anAccountGetsOneMoreCard() = demo { fixture ->
        val before = fixture.bank()
        val account = before.accounts.first()
        repeat(2) {
            fixture.http.put(AccountsApi.Card("card-1")) {
                setBody(IssueCardRequest(account.id, "mastercard", "Online"))
            }
        }

        val card = fixture.bank(before.version).cards.drop(before.cards.size).single()
        assertEquals(listOf(account.id, "mastercard", "Online"), listOf(card.accountId, card.network, card.name))
        assertTrue(CardNumber.isLuhnValid(card.number))
        fixture.http.put(AccountsApi.CardFrozen(card.id)) { setBody(CardFrozenRequest(isFrozen = true)) }
        val frozen = fixture.bank(before.version).cards.last()
        assertEquals("Online" to true, frozen.name to frozen.isFrozen)
    }

    @Test
    fun anEmptyAccountCloses() = demo { fixture ->
        val dollars = fixture.bank().accounts.single { it.currency == "USD" }
        val refused = assertFailsWith<ResponseException> { fixture.http.put(AccountsApi.AccountClosed(dollars.id)) }
        assertContains(refused.response.bodyAsText(), AccountsApiErrorCodes.NOT_EMPTY)

        fixture.http.put(TransfersApi.Own("t")) {
            setBody(OwnTransferRequest(dollars.id, fixture.bank().accounts.first().id, dollars.balanceMinor, "41.8"))
        }
        fixture.http.put(AccountsApi.AccountClosed(dollars.id))

        assertEquals(listOf(false, false, true, false), fixture.bank().accounts.map { it.closedAt != null })
    }

    @Test
    fun savingsCloseWithTheirMoneyAndOpenAgain() = demo { fixture ->
        val (current, savings) = fixture.bank().accounts.let { all -> all.first() to all.last() }
        val refused = assertFailsWith<ResponseException> { fixture.http.put(AccountsApi.AccountClosed(current.id)) }
        assertContains(refused.response.bodyAsText(), AccountsApiErrorCodes.SAVINGS_OPEN)

        fixture.http.put(AccountsApi.AccountClosed(savings.id))

        val after = fixture.bank().accounts
        assertEquals(0, after.last().balanceMinor)
        assertTrue(after.first().balanceMinor > current.balanceMinor + savings.balanceMinor, "With the interest")

        val rates = fixture.http.get(AccountsApi.SavingsRates()).body<SavingsRatesResponse>().rates
        assertEquals(listOf("UAH", "EUR", "USD"), rates.map { it.currency })
        fixture.http.put(AccountsApi.Account("new")) {
            setBody(OpenAccountRequest("Piggy bank", "UAH", AccountKinds.SAVINGS))
        }
        assertEquals(1000, fixture.bank().accounts.last().rateBasisPoints)
    }

    @Test
    fun refusalsAreProblemsTheAppKnows() = demo { fixture ->
        val error = assertFailsWith<ResponseException> {
            fixture.pay("payment-1", 100_000_000_00, fixture.transfers().recipients.first())
        }

        assertContains(error.response.bodyAsText(), TransfersApiErrorCodes.INSUFFICIENT_FUNDS)
    }

    @Test
    fun everyCardInTheChatsHasItsTransfer() = demo { fixture ->
        val cards = fixture.chats().flatMap { fixture.messages(it.id) }.mapNotNull { it.transferId }

        assertEquals(fixture.transfers().personTransfers.map { it.id }.toSet(), cards.toSet())
        assertEquals(3, cards.size)
    }

    @Test
    fun moneySentToAPersonArrivesAndShowsInTheChat() = demo { fixture ->
        val (chat, before) = fixture.chats().first() to fixture.bank()
        val hryvnias = before.accounts.first()
        val marta = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, chat.person.id)
        repeat(2) { fixture.pay("money", PaymentRequest(hryvnias.id, "M", marta, 100_00)) }

        assertEquals(PersonTransferStatuses.COMPLETED, fixture.personTransfer("money").status)
        val message = fixture.messages(chat.id).last()
        assertEquals("money" to DEMO_USER, message.transferId to message.senderId)
        val line = fixture.bank(before.version).transactions.single()
        assertEquals(chat.person.name to -100_00L, line.title to line.amountMinor)

        val dollars = before.accounts.single { it.currency == "USD" }
        val refused = assertFailsWith<ResponseException> {
            fixture.pay("dollars", PaymentRequest(dollars.id, "M", marta, 1_00))
        }
        assertContains(refused.response.bodyAsText(), TransfersApiErrorCodes.RECIPIENT_CURRENCY)
    }

    @Test
    fun whatIAmAskedForIsPaidOnce() = demo { fixture ->
        val asked = fixture.transfers().personTransfers.single { it.payerId == DEMO_USER && it.status == "open" }
        val payment = PaymentRequest(
            fromAccountId = fixture.bank().accounts.first().id,
            recipientName = "D",
            recipient = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, asked.receiverId),
            amountMinor = asked.amountMinor,
            requestId = asked.id,
        )
        fixture.pay("answer", payment)

        assertEquals(PersonTransferStatuses.COMPLETED, fixture.personTransfer(asked.id).status)
        val request = TransfersApi.Request(asked.id)
        val refused = assertFailsWith<ResponseException> { fixture.http.put(TransfersApi.Request.Declined(request)) }
        assertContains(refused.response.bodyAsText(), TransfersApiErrorCodes.REQUEST_CLOSED)
    }

    @Test
    fun peoplePayWhatIAskForUnlessITakeItBack() = demo { fixture ->
        val before = fixture.bank().accounts.first().balanceMinor
        val person = fixture.chats().first().person.id
        for (id in listOf("paid", "back")) {
            fixture.http.put(TransfersApi.Request(id)) { setBody(MoneyRequest(person, 50_00, "UAH")) }
        }
        fixture.http.put(TransfersApi.Request.Cancelled(TransfersApi.Request("back")))
        fixture.passAMinute()

        assertEquals(PersonTransferStatuses.COMPLETED, fixture.personTransfer("paid").status)
        assertEquals(PersonTransferStatuses.CANCELLED, fixture.personTransfer("back").status)
        assertEquals(before + 50_00, fixture.bank().accounts.first().balanceMinor)
    }

    @Test
    fun peopleReadAndAnswer() = demo { fixture ->
        val chat = fixture.chats().first()
        val history = fixture.messages(chat.id)
        fixture.http.put(ChatApi.Conversation.Message(ChatApi.Conversation(chat.id), "mine")) {
            setBody(MessageRequest("Hello!"))
        }
        fixture.passAMinute()

        val (mine, answer) = fixture.messages(chat.id).drop(history.size)
        assertEquals("Hello!" to DEMO_USER, mine.text to mine.senderId)
        assertEquals(chat.person.id, answer.senderId)
        assertTrue(answer.sentAt > mine.sentAt)
        assertTrue(fixture.chats().first().theirReadUpTo >= mine.sentAt)
        val signals = fixture.received().map { LiveSignal.decode(it) }
        assertEquals(LiveSignal.Connected, signals.first())
        assertContains(signals, LiveSignal.Typing(chat.id))
        assertContains(signals, LiveSignal.Changed(chat.id, fixture.chats().first().version))
    }

    @Test
    fun everySellerCanBeWrittenToAndAnswers() = demo { fixture ->
        val sellers = demoListings(now).map { it.seller }.filter { it.id != DEMO_USER }.distinct()
        assertEquals(3, sellers.size)
        for (seller in sellers) {
            val chat = fixture.http.post(ChatApi.PersonConversation(seller.id)).body<ConversationResponse>()
            assertEquals(chat, fixture.http.post(ChatApi.PersonConversation(seller.id)).body())
            assertEquals(seller.id to seller.name, chat.person.id to chat.person.name)
            fixture.http.put(ChatApi.Conversation.Message(ChatApi.Conversation(chat.id), "to-${seller.id}")) {
                setBody(MessageRequest("Is it still for sale?"))
            }
            fixture.passAMinute()

            assertEquals(seller.id, fixture.messages(chat.id).last().senderId)
        }
    }

    @Test
    fun someoneIsWaitingForAnAnswer() = demo { fixture ->
        val unread = fixture.chats().sumOf { chat ->
            fixture.messages(chat.id).count { it.senderId != DEMO_USER && it.sentAt > chat.myReadUpTo }
        }

        assertEquals(2, unread)
    }

    @Test
    fun theIdentityCheckIsPassed() = demo { fixture ->
        val application = fixture.http.get(KycApi()).body<ApplicationResponse>()

        assertEquals(ApplicationStatuses.APPROVED, application.status)
        assertNotNull(application.details.lastName)
    }

    @Test
    fun aRestartForgetsEverything() = demo { fixture ->
        val before = fixture.bank()
        fixture.pay("payment-1", 100_00, fixture.transfers().recipients.first())
        fixture.server.restart()
        fixture.passAMinute()

        assertEquals(before, fixture.bank().copy(cards = before.cards))
    }

    @Test
    fun theMarketplaceCanBeSearched() = demo { fixture ->
        suspend fun titles(query: MarketplaceApi.Listings) =
            fixture.http.get(query).body<ListingsResponse>().listings.map { it.title }
        val first = fixture.http.get(MarketplaceApi.Listings(limit = 3)).body<ListingsResponse>()
        val rest = fixture.http.get(MarketplaceApi.Listings(after = first.next)).body<ListingsResponse>()

        assertEquals("City bike, 28 inch", first.listings.first().title)
        assertEquals(titles(MarketplaceApi.Listings()), (first.listings + rest.listings).map { it.title })
        assertEquals(listOf("City bike, 28 inch"), titles(MarketplaceApi.Listings(text = "BIKE tyres")))
        assertEquals(
            listOf("Desk lamp", "Film camera"),
            titles(
                MarketplaceApi.Listings(currency = "UAH", minPrice = 400_00, maxPrice = 3_000_00, sort = "cheapest"),
            ),
        )
    }

    @Test
    fun everyListingHasItsPhoto() = demo { fixture ->
        val listings = fixture.http.get(MarketplaceApi.Listings()).body<ListingsResponse>().listings
        assertEquals(demoPhotoIds, demoListings(now).flatMap { it.photoIds }.toSet())
        for (size in PhotoSizes.ALL) {
            for (listing in listings) {
                val photo = fixture.http.get(MarketplaceApi.Photo(listing.coverPhotoId, size)).body<ByteArray>()
                assertEquals(listing.coverPhotoId, photo.decodeToString(), listing.title)
            }
        }
    }

    @Test
    fun theUserSellsAThing() = demo { fixture ->
        suspend fun mine() = fixture.http.get(MarketplaceApi.MyListings()).body<MyListingsResponse>().listings
        val request = ListingRequest(
            title = "Skates",
            description = "Size 39",
            priceMinor = 900_00,
            currency = "UAH",
            category = ListingCategories.SPORT,
            condition = ListingConditions.USED,
            city = "Lviv",
            photoIds = listOf("photo"),
        )
        suspend fun publish() = fixture.http.put(MarketplaceApi.Listing("skates")) { setBody(request) }
        assertFailsWith<ResponseException>("The photo isn't there") { publish() }

        for (size in PhotoSizes.ALL) {
            fixture.http.put(MarketplaceApi.Photo("photo", size)) {
                contentType(ContentType.Image.JPEG)
                setBody(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
            }
        }
        publish()
        assertEquals("Skates", mine().first().title)
        val photo = fixture.http.get(MarketplaceApi.Photo("photo", PhotoSizes.FULL)).body<ByteArray>()
        assertContentEquals(byteArrayOf(0xFF.toByte(), 0xD8.toByte()), photo)

        assertFailsWith<ResponseException>("Not the user's") {
            fixture.http.delete(MarketplaceApi.Listing("demo-bike"))
        }
        fixture.http.delete(MarketplaceApi.Listing("skates"))
        assertFalse(mine().any { it.title == "Skates" })
        assertFailsWith<ResponseException> { fixture.http.get(MarketplaceApi.Listing("skates")) }
    }

    private suspend fun Fixture.orders() = http.get(MarketplaceApi.MyOrders()).body<MyOrdersResponse>().orders

    private suspend fun Fixture.listing(id: String) = http.get(MarketplaceApi.Listing(id)).body<ListingResponse>()

    private suspend fun Fixture.balance(currency: String) =
        bank().accounts.first { it.currency == currency }.balanceMinor

    private suspend fun Fixture.buyTheBike(id: String, amountMinor: Long = 6_500_00, locker: String? = null) {
        val person = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, demoMarko.id)
        val account = bank().accounts.first { it.currency == "UAH" }.id
        pay(id, PaymentRequest(account, demoMarko.name, person, amountMinor, heldFor = "demo-bike", heldTerms = locker))
    }

    @Test
    fun aDemoStartsWithDifferentOrders() = demo { fixture ->
        val orders = fixture.orders()

        assertEquals(
            setOf(
                OrderStatuses.PAID,
                OrderStatuses.SHIPPED,
                OrderStatuses.COMPLETED,
                OrderStatuses.CANCELLED,
            ),
            orders.map { it.status }.toSet(),
        )
        val payments = fixture.transfers().payments.associateBy { it.id }
        val lines = fixture.bank().transactions
        for (order in orders.filter { !it.isMineToSell }) {
            assertEquals(order.priceMinor, payments.getValue(order.id).amountMinor)
            val isBack = order.status == OrderStatuses.CANCELLED
            val moved = lines.filter { it.paymentId == order.id }.sumOf { it.amountMinor }
            assertEquals(if (isBack) 0 else -order.priceMinor, moved)
        }
    }

    @Test
    fun aPurchaseHoldsTheMoneyUntilItIsConfirmed() = demo { fixture ->
        val before = fixture.balance("UAH")
        fixture.buyTheBike("purchase")
        assertEquals(before - 6_500_00, fixture.balance("UAH"))
        assertEquals(ListingStatuses.RESERVED, fixture.listing("demo-bike").status)
        assertEquals(PaymentStatuses.PENDING, fixture.transfers().payments.single { it.id == "purchase" }.status)

        fixture.passAMinute()
        assertTrue(MarketplaceSignal.CHANGED in fixture.received())
        assertEquals(OrderStatuses.HANDED_OVER, fixture.orders().first().status)

        fixture.http.put(MarketplaceApi.Order.Received(MarketplaceApi.Order("purchase")))
        assertEquals(OrderStatuses.COMPLETED, fixture.orders().first().status)
        assertEquals(PaymentStatuses.COMPLETED, fixture.transfers().payments.single { it.id == "purchase" }.status)
        assertEquals(ListingStatuses.SOLD, fixture.listing("demo-bike").status)
        assertEquals(before - 6_500_00, fixture.balance("UAH"))
    }

    @Test
    fun aPurchaseComesToTheLocker() = demo { fixture ->
        suspend fun find(text: String?) =
            fixture.http.get(MarketplaceApi.Lockers(text = text)).body<LockersResponse>().lockers
        assertEquals(setOf("Lviv"), find("lviv").map { it.city }.toSet())
        assertTrue(find(null).size > find("lviv").size)
        assertFailsWith<ResponseException> { fixture.buyTheBike("nowhere", locker = "LVI99") }

        fixture.buyTheBike("purchase", locker = "LVI01")
        assertEquals(ParcelStatuses.ANNOUNCED, fixture.orders().first().parcel?.status)
        val collected = MarketplaceApi.Order.Collected(MarketplaceApi.Order("purchase"))
        assertFailsWith<ResponseException> { fixture.http.put(collected) }

        fixture.passAMinute()
        val shipped = fixture.orders().first()
        assertEquals(OrderStatuses.SHIPPED to ParcelStatuses.READY, shipped.status to shipped.parcel?.status)
        assertFailsWith<ResponseException> {
            fixture.http.put(MarketplaceApi.Order.Cancelled(MarketplaceApi.Order("purchase")))
        }
        fixture.http.put(collected)
        assertEquals(OrderStatuses.HANDED_OVER, fixture.orders().first().status)
        fixture.http.put(MarketplaceApi.Order.Received(MarketplaceApi.Order("purchase")))
        assertEquals(OrderStatuses.COMPLETED, fixture.orders().first().status)
    }

    @Test
    fun aCancelledPurchaseGivesTheMoneyBack() = demo { fixture ->
        val before = fixture.balance("UAH")
        assertFailsWith<ResponseException> { fixture.buyTheBike("cheap", amountMinor = 1_00) }
        fixture.buyTheBike("purchase")
        assertFailsWith<ResponseException> { fixture.buyTheBike("again") }

        fixture.http.put(MarketplaceApi.Order.Cancelled(MarketplaceApi.Order("purchase")))
        fixture.passAMinute()

        assertEquals(OrderStatuses.CANCELLED, fixture.orders().first().status)
        assertEquals(ListingStatuses.ACTIVE, fixture.listing("demo-bike").status)
        assertEquals(before, fixture.balance("UAH"))
    }

    @Test
    fun theBuyerPaysForWhatTheUserHandsOver() = demo { fixture ->
        val before = fixture.balance("EUR")
        val sale = fixture.orders().single { it.isMineToSell && it.status == OrderStatuses.PAID }
        assertFailsWith<ResponseException> { fixture.http.delete(MarketplaceApi.Listing(sale.listingId)) }

        fixture.http.put(MarketplaceApi.Order.HandedOver(MarketplaceApi.Order(sale.id)))
        assertEquals(before, fixture.balance("EUR"))
        fixture.passAMinute()

        assertEquals(before + sale.priceMinor, fixture.balance("EUR"))
        assertEquals(OrderStatuses.COMPLETED, fixture.orders().single { it.id == sale.id }.status)
    }

    @Test
    fun theGroupsKeepWhatIsDoneInThem() = demo { fixture ->
        suspend fun changes(after: Long = 0): GroupChangesResponse =
            fixture.http.get(SplitApi.Group.Changes(VIENNA, after)).body()
        val groups = fixture.http.get(SplitApi.Groups()).body<GroupsResponse>().groups
        assertEquals(listOf("demo-vienna", "demo-flat"), groups.map { it.id })
        val before = changes()
        assertEquals(4, before.expenses.size)
        val (me, marta, danylo) = before.group.members.map { it.id }

        val split = SplitDto(SplitKinds.EXACT, listOf(ParticipantDto(me, 30_00), ParticipantDto(marta, 15_00)))
        fixture.http.put(SplitApi.Group.Expense(VIENNA, "boat")) {
            setBody(ExpenseRequest("change", "Boat trip", 45_00, danylo, split))
        }
        fixture.http.delete(SplitApi.Group.Member(VIENNA, marta, RemovedShares.REDISTRIBUTE))
        fixture.http.delete(SplitApi.Group.Expense(VIENNA, before.expenses.first().id))
        fixture.http.put(SplitApi.Group.Settlement(VIENNA, "cash")) {
            setBody(SettlementRequest(danylo, me, 5_00))
        }
        fixture.passAMinute()

        assertTrue(SplitSignal.CHANGED in fixture.received())
        val after = changes(before.upTo)
        assertEquals(listOf(ParticipantDto(me, 45_00)), after.expenses.single { it.id == "boat" }.split.participants)
        assertEquals(listOf(before.expenses.first().id), after.deletedExpenses)
        assertEquals(listOf("cash"), after.settlements.map { it.id })
        assertTrue(after.group.members.single { it.id == marta }.isRemoved)
    }

    @Test
    fun anInvitationIsAcceptedAndWhoeverIsInvitedJoins() = demo { fixture ->
        suspend fun members() = fixture.http.get(
            SplitApi.Group.Changes(VIENNA, 0),
        ).body<GroupChangesResponse>().group.members
        suspend fun invitations() =
            fixture.http.get(SplitApi.Invitations()).body<InvitationsResponse>().invitations
        val invitation = invitations().single()

        fixture.http.put(SplitApi.Invitation.Accepted(SplitApi.Invitation(invitation.id)))
        assertEquals(emptyList(), invitations())
        val newest = fixture.http.get(SplitApi.Groups()).body<GroupsResponse>().groups.first()
        val joined = fixture.http.get(SplitApi.Group.Changes(SplitApi.Group(newest.id), 0)).body<GroupChangesResponse>()
        assertEquals(invitation.groupName, joined.group.name)
        assertTrue(joined.group.ownerId != joined.group.myMemberId)

        val (me, marta, danylo) = members().map { it.id }
        listOf(marta, danylo).forEach { id ->
            fixture.http.put(SplitApi.Group.Member.Invitation(SplitApi.Group.Member(VIENNA, id))) {
                setBody(InvitationRequest("friend@example.com"))
            }
        }
        assertEquals(listOf(null, me, me), members().map { it.invitedBy })
        fixture.http.delete(SplitApi.Group.Member.Invitation(SplitApi.Group.Member(VIENNA, danylo)))
        fixture.passAMinute()
        assertEquals(listOf(true, true, false), members().map { it.hasAccount })

        fixture.http.delete(SplitApi.Group.Me(VIENNA))
        assertTrue(fixture.http.get(SplitApi.Groups()).body<GroupsResponse>().groups.none { it.id == VIENNA.id })
    }

    @Test
    fun somebodyJoinsWithACodeUnlessItIsTurnedOff() = demo { fixture ->
        val codes = SplitApi.Group.Codes(VIENNA)
        suspend fun accounts() = fixture.http.get(SplitApi.Group.Changes(VIENNA, 0)).body<GroupChangesResponse>()
            .group.members.map { it.hasAccount }

        fixture.http.post(codes)
        fixture.http.delete(codes)
        fixture.passAMinute()
        assertEquals(listOf(true, false, false), accounts())

        fixture.http.post(codes)
        fixture.passAMinute()
        assertEquals(listOf(true, true, false), accounts())
    }

    @Test
    fun aScannedCodeLeadsToAGroupOfSomebodyElse() = demo { fixture ->
        suspend fun open() = fixture.http.post(SplitApi.OpenedCodes()) { setBody(JoinCodeRequest("any")) }
            .body<JoinCodeResponse>()
        val offer = open()
        assertEquals(listOf("Nadia", "Olenka"), offer.names.map { it.name })
        assertFalse(offer.isMember)

        val me = offer.names.last().memberId
        val groupId = fixture.http.post(SplitApi.JoinedGroups()) { setBody(JoinGroupRequest("any", me)) }
            .body<JoinedGroupResponse>().groupId

        val group = fixture.http.get(SplitApi.Group.Changes(SplitApi.Group(groupId), 0))
            .body<GroupChangesResponse>().group
        assertEquals(me, group.myMemberId)
        assertEquals(3, group.members.size)
        assertTrue(open().isMember)
    }

    private companion object {
        val VIENNA = SplitApi.Group("demo-vienna")
    }
}
