package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.core.network.DemoServer
import io.github.patrikstar.plaza.core.network.LiveSocket
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.DocumentTypes
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/**
 * The part of our server that a demo needs, in memory: a bank that settles payments, people who answer in Chat and
 * sell things, subscriptions, loans, trains, shared expenses, a profile and a passed identity check. Everybody in it is
 * made up.
 *
 * @param scope what goes on by itself runs here: an answer in a chat, the other bank's decision.
 */
public class InAppDemoServer(
    scope: CoroutineScope,
    private val photos: DemoPhotos,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : DemoServer {
    private val events = scope + SupervisorJob(scope.coroutineContext[Job])

    /** A slow listener makes a change wait; it doesn't lose the signal. */
    private val signals = MutableSharedFlow<String>()

    /** Requests come in parallel, and the state isn't made for that. */
    private val mutex = Mutex()
    private var accounts = newAccounts()
    private var chats = newChats()
    private var transfers = newTransfers()
    private var profile = DemoProfile()
    private var marketplace = newMarketplace()
    private var subscriptions = newSubscriptions()
    private var loans = newLoans()
    private var tickets = newTickets()
    private var split = DemoSplit(::happen)

    override val engine: HttpClientEngine = MockEngine { request ->
        val body = request.body.toByteArray()
        val answer = mutex.withLock {
            answer(DemoRequest(request.method, request.url.segments, request.url.parameters, body))
        }
        respond(answer.body, answer.status, headersOf(HttpHeaders.ContentType, answer.type.toString()))
    }

    override val live: LiveSocket = LiveSocket { _, onFrame ->
        signals.onSubscription { emit(LiveSignal.Connected.encode()) }.collect { onFrame(it) }
    }

    override suspend fun restart() {
        events.coroutineContext.job.cancelChildren()
        mutex.withLock {
            accounts = newAccounts()
            chats = newChats()
            transfers = newTransfers()
            profile = DemoProfile()
            marketplace = newMarketplace()
            subscriptions = newSubscriptions()
            loans = newLoans()
            tickets = newTickets()
            split = DemoSplit(::happen)
        }
    }

    private fun newAccounts() = DemoAccounts(clock, timeZone(), ::happen)

    private fun newSubscriptions() = DemoSubscriptions(today(), accounts, ::happen)

    private fun newLoans() = DemoLoans(clock, today(), accounts, ::happen)

    private fun newTickets() = DemoTickets(clock, accounts, ::happen)

    private fun today() = clock.now().toLocalDateTime(timeZone()).date

    private fun newChats() = DemoChats(clock, ::happen)

    /** After the transfers, which hold its money. */
    private fun newMarketplace(): DemoMarketplace =
        DemoMarketplace(clock, accounts, photos, ::happen, transfers::endHold)

    /** After the accounts and the chats: it moves money in the ones, and shows it in the others. */
    private fun newTransfers(): DemoTransfers = DemoTransfers(
        clock,
        accounts,
        ::happen,
        chats::showMoney,
        // Asked for only when somebody pays: the marketplace is made after this.
        buy = { paymentId, request, currency -> marketplace.orders.buy(paymentId, request, currency) },
    )

    /** Runs [event] by itself; its steps change the state only inside `step`. */
    private fun happen(event: suspend DemoEvent.() -> Unit) {
        events.launch { DemoEvent(mutex, signals::emit).event() }
    }

    private suspend fun answer(request: DemoRequest): DemoAnswer = when (request.path.getOrNull(1)) {
        "accounts" -> accounts.answer(request)
        "transfers" -> transfers.answer(request)
        "chat" -> chats.answer(request)
        "profile" -> profile.answer(request)
        "marketplace" -> marketplace.answer(request)
        "subscriptions" -> subscriptions.answer(request)
        "loans" -> loans.answer(request)
        "tickets" -> tickets.answer(request)
        "split" -> split.answer(request)
        "kyc" -> if (request.method == HttpMethod.Get) {
            DemoAnswer.ok(ApplicationResponse.serializer(), approvedApplication)
        } else {
            conflict(KycApiErrorCodes.NOT_EDITABLE)
        }
        else -> DemoAnswer.notFound
    }
}

/** What happens without a request. */
internal class DemoEvent(private val mutex: Mutex, private val signal: suspend (String) -> Unit) {
    /** Changes the state, then sends the signal it returns. */
    suspend fun step(change: () -> String) = signal(mutex.withLock { change() })
}

/** Starts something that goes on by itself. */
internal typealias Happen = (suspend DemoEvent.() -> Unit) -> Unit

private val approvedApplication = ApplicationResponse(
    status = ApplicationStatuses.APPROVED,
    details = ApplicationDetails(
        firstName = "Olena",
        lastName = "Koval",
        birthDate = "1994-05-17",
        taxNumber = "4821",
        documentType = DocumentTypes.ID_CARD,
        documentNumber = "7306",
        documentExpiresOn = "2034-05-17",
        country = "UA",
        city = "Lviv",
        street = "Rynok Square 1",
        postalCode = "79000",
        currency = "UAH",
    ),
)
