package io.github.patrikstar.plaza.feature.tickets.presentation.seats

import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.PlanArea
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSection
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShapeKind
import io.github.patrikstar.plaza.feature.tickets.domain.SeatClass
import io.github.patrikstar.plaza.feature.tickets.domain.SeatPlan
import io.github.patrikstar.plaza.feature.tickets.domain.TicketRules
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import io.github.patrikstar.plaza.feature.tickets.presentation.navigation.TicketsRoute
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.InjectedParam

/** The plan of an event, where other people take seats at the same time (ADR-056). */
public class SeatsViewModel internal constructor(
    @InjectedParam private val route: TicketsRoute.Seats,
    private val repository: TicketsRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<SeatsUiState, SeatsIntent, SeatsEffect>(SeatsUiState()) {

    private val offer: Offer? = repository.findOffer(route.eventId)
    private val prices: Map<SeatClass, Money> = offer?.classes.orEmpty().associate { it.seatClass to it.price }
    private var plan = SeatPlan(emptyList())

    /** As the server last said, with mine among them. */
    private var taken = emptySet<String>()

    /** Those I have asked to hold: until they are seen free again, "taken" means by me. */
    private var held = emptySet<String>()
    private var chosen = emptySet<String>()
    private var sectionId: String? = null

    /** The same for every try with the same seats, so a hold whose answer was lost isn't refused. */
    private var orderId = newOrderId()
    private var isHolding = false

    init {
        flow {
            if (offer == null) return@flow emit(null)
            val plan = repository.plan(offer.event.planId).getOrThrow()
            emitAll(repository.observeTakenSeats(offer.event.id).map { plan to it })
        }.observeScreenContent(
            onBack = { navigator.back() },
            onValue = { loaded ->
                if (loaded == null) {
                    showNotFound()
                } else {
                    plan = loaded.first
                    taken = loaded.second
                    held = held intersect taken
                    // While the answer is on its way, nobody knows whose they are.
                    if (!isHolding) dropGoneSeats()
                    show()
                }
            },
        )
    }

    override fun onIntent(intent: SeatsIntent) {
        when (intent) {
            is SeatsIntent.SectionSelected -> {
                sectionId = intent.sectionId
                show()
            }
            is SeatsIntent.ListToggled -> reduce { copy(isList = intent.isList) }
            is SeatsIntent.SeatClicked -> toggle(intent.seatId)
            SeatsIntent.ContinueClicked -> hold()
            SeatsIntent.BackClicked -> navigator.back()
        }
    }

    private fun toggle(seatId: String) {
        if (isHolding) return
        chosen = when {
            seatId in chosen -> chosen - seatId
            seatId in takenByOthers() -> return
            chosen.size == TicketRules.MAX_SEATS -> return emit(SeatsEffect.TooManySeats(TicketRules.MAX_SEATS))
            else -> chosen + seatId
        }
        orderId = newOrderId()
        show()
    }

    private fun hold() {
        if (isHolding || chosen.isEmpty()) return
        isHolding = true
        held = held + chosen
        launchWithLoading {
            try {
                repository.hold(orderId, route.eventId, chosen)
                    .onSuccess {
                        navigator.navigate(TicketsRoute.Checkout(orderId.value))
                        // These seats may be held once more after this order is over.
                        orderId = newOrderId()
                    }
                    .onError { error ->
                        when (error.code) {
                            // The repository asks for the taken ones again, which says what is gone.
                            TicketsErrorCodes.SEATS_TAKEN -> held = emptySet()
                            TicketsErrorCodes.EVENT_STARTED -> showDialog(SeatsDialog.EventStarted)
                            TicketsErrorCodes.HOLD_OVER -> {
                                orderId = newOrderId()
                                showError(error)
                            }
                            else -> showError(error)
                        }
                    }
            } finally {
                isHolding = false
                dropGoneSeats()
                show()
            }
        }
    }

    private fun takenByOthers() = taken - held

    private fun dropGoneSeats() {
        val gone = chosen intersect takenByOthers()
        if (gone.isEmpty()) return
        val seats = chosenSeats().filter { it.id in gone }
        chosen = chosen - gone
        orderId = newOrderId()
        emit(SeatsEffect.SeatsGone(seats))
    }

    private fun chosenSeats(): List<ChosenSeat> = plan.sections.flatMap { section ->
        section.seats.filter { it.id in chosen }.map { ChosenSeat(it.id, section.name, it.number, it.row) }
    }

    private fun show() {
        val takenByOthers = takenByOthers()
        val sections = plan.sections.map { section ->
            SectionItem(section.id, section.name, free = section.seats.count { it.id !in takenByOthers })
        }
        // Not a full one to begin with.
        val shown = sectionId ?: (sections.firstOrNull { it.free > 0 } ?: sections.firstOrNull())?.id
        sectionId = shown
        val seats = plan.sections.flatMap { it.seats }.filter { it.id in chosen }
        val total = seats.mapNotNull { prices[it.seatClass] }.reduceOrNull(Money::plus)
        reduce {
            copy(
                isLoading = false,
                event = offer?.event?.toUi(),
                sections = sections,
                section = plan.sections.firstOrNull { it.id == shown }?.toUi(takenByOthers),
                chosen = chosenSeats(),
                total = total?.let(moneyFormatter::formatAbsolute),
            )
        }
    }

    private fun PlanSection.toUi(takenByOthers: Set<String>): SectionPlanUi {
        val formatted = prices.mapValues { (_, price) -> moneyFormatter.formatAbsolute(price) }
        val classes = seats.map { it.seatClass }.toSet()
        return SectionPlanUi(
            id = id,
            name = name,
            width = width,
            height = height,
            seats = seats.map { seat ->
                SeatUi(
                    id = seat.id,
                    number = seat.number,
                    seatClass = seat.seatClass.toUi(),
                    price = formatted[seat.seatClass].orEmpty(),
                    status = when (seat.id) {
                        in chosen -> SeatStatusUi.Chosen
                        in takenByOthers -> SeatStatusUi.Taken
                        else -> SeatStatusUi.Free
                    },
                    area = seat.area.toUi(),
                    row = seat.row,
                )
            },
            shapes = shapes.map { shape ->
                val kind = when (shape.kind) {
                    PlanShapeKind.Table -> ShapeKindUi.Table
                    PlanShapeKind.Wall -> ShapeKindUi.Wall
                    PlanShapeKind.Screen -> ShapeKindUi.Screen
                }
                ShapeUi(kind, shape.area.toUi())
            },
            classes = formatted.filterKeys { it in classes }.map { (seatClass, price) ->
                ClassPriceUi(seatClass.toUi(), price)
            },
        )
    }
}

private fun PlanArea.toUi() = AreaUi(x, y, width, height)

private fun newOrderId() = OrderId(Uuid.random().toString())
