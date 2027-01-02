package io.github.patrikstar.plaza.feature.tickets.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.accounts.api.AccountId
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.accounts.api.BankAccount
import io.github.patrikstar.plaza.feature.accounts.api.BankCard
import io.github.patrikstar.plaza.feature.accounts.api.CardExpiry
import io.github.patrikstar.plaza.feature.accounts.api.CardId
import io.github.patrikstar.plaza.feature.accounts.api.CardNetwork
import io.github.patrikstar.plaza.feature.accounts.api.SavingsAccount
import io.github.patrikstar.plaza.feature.accounts.api.TransactionCursor
import io.github.patrikstar.plaza.feature.accounts.api.TransactionPage
import io.github.patrikstar.plaza.feature.accounts.api.TransactionQuery
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.ClassOffer
import io.github.patrikstar.plaza.feature.tickets.domain.Film
import io.github.patrikstar.plaza.feature.tickets.domain.FilmGenre
import io.github.patrikstar.plaza.feature.tickets.domain.FilmShowing
import io.github.patrikstar.plaza.feature.tickets.domain.LastTicketKind
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.PlanArea
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSeat
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSection
import io.github.patrikstar.plaza.feature.tickets.domain.Poster
import io.github.patrikstar.plaza.feature.tickets.domain.PosterMotif
import io.github.patrikstar.plaza.feature.tickets.domain.SeatClass
import io.github.patrikstar.plaza.feature.tickets.domain.SeatPlan
import io.github.patrikstar.plaza.feature.tickets.domain.Ticket
import io.github.patrikstar.plaza.feature.tickets.domain.TicketEvent
import io.github.patrikstar.plaza.feature.tickets.domain.TicketKind
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.domain.TrainTrip
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

internal data object Home : Route

internal val moment = Instant.parse("2027-01-01T22:30:00Z")

internal val kyiv = City("KYI", "Kyiv", mapOf("uk" to "Київ"), TimeZoneContext.System.get("Europe/Kyiv"))
internal val warsaw = City("WAW", "Warsaw", mapOf("uk" to "Варшава"), TimeZoneContext.System.get("Europe/Warsaw"))
internal val reykjavik = City("REY", "Reykjavik", emptyMap(), TimeZone.UTC)

internal fun event(startsIn: Duration = 30.hours) = TicketEvent(
    id = "131",
    title = "Train 131 Kyiv – Warsaw",
    startsAt = moment + startsIn,
    timeZone = kyiv.timeZone,
    planId = "plan",
    train = TrainTrip("131", kyiv, warsaw, arrivesAt = moment + startsIn + 15.hours + 30.minutes),
)

internal fun order(id: String, status: OrderStatus = OrderStatus.Paid, startsIn: Duration = 30.hours) = TicketOrder(
    id = OrderId(id),
    event = event(startsIn),
    status = status,
    tickets = listOf(Ticket("1-1", "1", "1", SeatClass.Second, uah(100_00), "qr")),
    total = uah(100_00),
    payUntil = if (status == OrderStatus.Held) moment + 10.minutes else null,
)

internal val film = Film(
    id = "orbit",
    title = "Quiet Orbit",
    localTitles = mapOf("uk" to "Тиха орбіта"),
    description = "A voice in space.",
    localDescriptions = emptyMap(),
    genre = FilmGenre.ScienceFiction,
    minutes = 124,
    minAge = 12,
    poster = Poster(PosterMotif.Planet, topColor = 0x1B1F4B, bottomColor = 0x6C4AB6),
    timeZone = kyiv.timeZone,
)

internal fun showing(id: String, startsIn: Duration, vararg free: Int) = Offer(
    TicketEvent(
        id = id,
        title = film.title,
        startsAt = moment + startsIn,
        timeZone = film.timeZone,
        planId = "hall",
        film = FilmShowing(film.id, film.localTitles, hall = "1", endsAt = moment + startsIn + film.minutes.minutes),
    ),
    listOf(SeatClass.Standard to 200_00L, SeatClass.Comfort to 300_00L).zip(free.toList()) { (seatClass, price), left ->
        ClassOffer(seatClass, uah(price), left)
    },
)

internal class FakeLastTicketKind(var kind: TicketKind = TicketKind.Trains) : LastTicketKind {
    /** How long the disk takes. */
    var delay = Duration.ZERO

    override suspend fun get(): TicketKind {
        delay(delay)
        return kind
    }

    override suspend fun set(kind: TicketKind) {
        this.kind = kind
    }
}

/** Two carriages with five seats each; the first seat of each is of the first class. */
internal val plan = SeatPlan(
    listOf("1", "2").map { id ->
        PlanSection(
            id = id,
            name = id,
            width = 60,
            height = 12,
            seats = List(5) {
                val seatClass = if (it == 0) SeatClass.First else SeatClass.Second
                PlanSeat("$id-${it + 1}", "${it + 1}", seatClass, PlanArea(it * 12, 0, 10, 10))
            },
            shapes = emptyList(),
        )
    },
)

internal val offer = Offer(
    event(),
    listOf(ClassOffer(SeatClass.Second, uah(100_00), free = 8), ClassOffer(SeatClass.First, uah(160_00), free = 2)),
)

/** What it is asked to do is recorded; with an [error] it fails. */
internal class FakeTicketsRepository : TicketsRepository {
    val orders = MutableStateFlow(emptyList<TicketOrder>())
    val hold = MutableStateFlow<TicketOrder?>(null)
    val taken = MutableStateFlow(emptySet<String>())
    var offers = listOf(offer)
    var films = listOf(film)
    var showings = emptyList<Offer>()
    var error: String? = null

    /** Only for what is on at the cinema. */
    var cinemaError: String? = null
    val searches = mutableListOf<LocalDate>()
    val holds = mutableListOf<Pair<OrderId, Set<String>>>()
    val done = mutableListOf<String>()

    /** What the server changes before its answer comes. */
    var beforeAnswer: suspend () -> Unit = {}

    private suspend fun answer(): Outcome<Unit> {
        beforeAnswer()
        return error?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(Unit)
    }

    override fun observeCities(): Flow<List<City>> = flowOf(listOf(kyiv, reykjavik, warsaw))

    override suspend fun trains(fromCityId: String, toCityId: String, day: LocalDate): Outcome<List<Offer>> {
        searches += day
        return Outcome.Success(offers)
    }

    override suspend fun films(): Outcome<List<Film>> =
        cinemaError?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(films)

    override fun findFilm(filmId: String): Film? = films.firstOrNull { it.id == filmId }

    override suspend fun showings(filmId: String, day: LocalDate): Outcome<List<Offer>> {
        searches += day
        return cinemaError?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(showings)
    }

    override fun findOffer(eventId: String): Offer? = offers.firstOrNull { it.event.id == eventId }

    override suspend fun plan(planId: String): Outcome<SeatPlan> = Outcome.Success(plan)

    override fun observeTakenSeats(eventId: String): Flow<Set<String>> = taken

    override fun observeOrders(): Flow<List<TicketOrder>> = orders

    override fun observeKnownOrders(): Flow<List<TicketOrder>> = orders

    override fun observeHold(): Flow<TicketOrder?> = hold

    override suspend fun refresh(): Outcome<Unit> {
        done += "refresh"
        return answer()
    }

    override suspend fun hold(id: OrderId, eventId: String, seatIds: Set<String>): Outcome<Unit> {
        holds += id to seatIds
        return answer()
    }

    override suspend fun giveUp(id: OrderId): Outcome<Unit> {
        done += "give up ${id.value}"
        return answer()
    }

    override suspend fun pay(id: OrderId, cardId: String): Outcome<Unit> {
        done += "pay ${id.value} from $cardId"
        return answer()
    }

    override suspend fun refund(id: OrderId): Outcome<Unit> {
        done += "refund ${id.value}"
        return answer()
    }
}

internal fun card(
    id: String,
    currency: Currency = Currency.UAH,
    isFrozen: Boolean = false,
): Pair<BankAccount, BankCard> {
    val account = BankAccount(AccountId("account of $id"), "Account", "UA", Money(0, currency))
    return account to BankCard(
        id = CardId(id),
        accountId = account.id,
        network = CardNetwork.Visa,
        number = CardNumber.of("400099123456482"),
        expiry = CardExpiry(month = 8, year = 2029),
        cvv = "417",
        holder = "OLENA KOVAL",
        isFrozen = isFrozen,
    )
}

internal class FakeAccounts(vararg cards: Pair<BankAccount, BankCard>) : AccountsSource {
    private val cards = MutableStateFlow(cards.toList())

    override fun observeAccounts() = cards.map { all -> all.map { it.first } }

    override fun observeSavings() = flowOf(emptyList<SavingsAccount>())

    override fun observeClosedAccounts() = flowOf(emptyList<BankAccount>())

    override fun observeCards() = cards.map { all -> all.map { it.second } }

    override suspend fun transactionsPage(
        accountId: AccountId,
        query: TransactionQuery,
        after: TransactionCursor?,
        limit: Int,
    ): Outcome<TransactionPage> = error("Not read here")

    override fun observeHistoryChanges(accountId: AccountId) = emptyFlow<Unit>()

    override suspend fun refresh() = Outcome.Success(Unit)
}
