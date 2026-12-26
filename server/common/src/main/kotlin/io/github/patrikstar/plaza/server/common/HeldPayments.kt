package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID

/**
 * Money that has left the payer and waits until what it pays for is settled (ADR-050).
 *
 * @property id made by the app; whoever sells knows the purchase by it, too.
 * @property heldFor what is bought, opaque to `server:transfers`.
 * @property terms how it changes hands; opaque, too.
 */
class HeldPayment(
    val id: UUID,
    val payerId: UUID,
    val receiverId: UUID,
    val amount: Money,
    val heldFor: UUID,
    val terms: String?,
)

/**
 * Decides whether money may be held, and later ends the hold through [HeldPayments]; `server:marketplace` implements it.
 */
interface HeldPaymentListener {
    /** Whether [payment] would be accepted now. Writes nothing, and works inside a transaction like [onHeld]. */
    fun accepts(payment: HeldPayment): Boolean

    /**
     * Writes what [payment] buys, in the transaction that takes the money: both are kept, or neither is. `false` refuses
     * it.
     */
    fun onHeld(payment: HeldPayment): Boolean

    /** After the transaction: whoever hears of the purchase must find it. */
    fun announce(payment: HeldPayment)
}

/** The other end of a [HeldPaymentListener]; `server:transfers` implements it. */
interface HeldPayments {
    /**
     * Runs [decide] in a transaction in which nobody else can touch the money of the two people, and does with the held
     * money what it says. What [decide] writes is kept together with that. `null` leaves the money where it is.
     */
    suspend fun end(paymentId: UUID, decide: () -> HoldEnd?)
}

enum class HoldEnd {
    /** The receiver gets the money. */
    Release,

    /** The payer gets it back. */
    Refund,
}

/** Money that is held keeps the accounts and the profiles of both people; `server:transfers` implements it. */
fun interface UnsettledMoney {
    /**
     * The currencies of what is held from [userId] or for them. Works inside the caller's transaction, and until its end
     * nothing new can be held.
     */
    fun currenciesOf(userId: UUID): Set<Currency>
}
