package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountResponse
import io.github.patrikstar.plaza.feature.accounts.contract.CardResponse
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.shared.kernel.Iban
import kotlin.random.Random
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * The demo's accounts: three, each with a card, savings, a loan, and about four months of history that end now.
 * Made from a fixed random seed: every demo tells the same story, moved to its own dates.
 */
internal class DemoAccountsStory(private val now: Instant, private val timeZone: TimeZone) {
    private val random = Random(SEED)
    private val today = now.toLocalDateTime(timeZone).date

    private val regular = account(REGULAR, "Regular account", "UAH", "2600700012345678901")
    private val euros = account(EUROS, "Currency account", "EUR", "2600700012345678902")
    private val dollars = account("dollars", "Currency account", "USD", "2600700012345678903")

    private val savings = account("savings", "Savings", "UAH", "2600700012345678904")
        .copy(kind = AccountKinds.SAVINGS, rateBasisPoints = demoSavingsRate("UAH"))

    val accounts: List<AccountResponse> = listOf(regular, euros, dollars, savings)

    val cards: List<CardResponse> = listOf(
        card(regular, "visa", "123456482", cvv = "417", expiryMonth = 8, years = 3),
        card(euros, "mastercard", "987654193", cvv = "582", expiryMonth = 3, years = 2),
        card(dollars, "visa", "555012377", cvv = "903", expiryMonth = 11, years = 4),
    )

    val lines: List<TransactionResponse> = buildList {
        val firstDay = today.minus(HISTORY_DAYS, DateTimeUnit.DAY)
        add(line(regular, 50_000_00, TransactionKinds.WELCOME_BONUS, BANK_NAME, firstDay, OPENING_HOUR))
        add(line(euros, 1_200_00, TransactionKinds.INCOME, "Northwind Studio", firstDay, OPENING_HOUR))
        add(line(dollars, 850_00, TransactionKinds.INCOME, "Contoso Conference", firstDay, OPENING_HOUR))
        for (daysAgo in HISTORY_DAYS - 1 downTo 0) {
            val date = today.minus(daysAgo, DateTimeUnit.DAY)
            when (date.day) {
                5 -> add(line(regular, 62_000_00, TransactionKinds.INCOME, "Plaza Labs", date, hour = 10))
                10 -> add(purchase(regular, date, utilities))
                20 -> add(line(euros, 450_00, TransactionKinds.INCOME, "Northwind Studio", date, hour = 12))
            }
            repeat(random.nextInt(1, 4)) { add(purchase(regular, date, hryvniaMerchants.pick())) }
            if (random.nextInt(4) == 0) add(purchase(euros, date, euroMerchants.pick()))
        }
        addSavings(firstDay)
        addLoan(demoLoan(today))
        // Today's story ends now.
        removeAll { it.occurredAt > now.toEpochMilliseconds() }
        (demoPayments(now) + demoOrderPayments(now)).forEach {
            add(payment(it))
            if (it.status == PaymentStatuses.REJECTED) add(refund(it))
        }
        demoTicketOrders(now).forEach { add(tickets(it)) }
        demoOrders(now).filter { it.isMineToSell && it.status == OrderStatuses.COMPLETED }.forEach { add(sale(it)) }
    }

    /** A part of every salary is put aside, and every month brings its interest. */
    private fun MutableList<TransactionResponse>.addSavings(firstDay: LocalDate) {
        generateSequence(firstDay) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= today }.forEach { date ->
            when (date.day) {
                1 -> {
                    val earned = savingsInterest(savings, this, date.minus(1, DateTimeUnit.MONTH), until = date)
                    if (earned > 0) add(line(savings, earned, TransactionKinds.INTEREST, BANK_NAME, date, OPENING_HOUR))
                }
                SAVING_DAY -> {
                    add(line(regular, -SAVED, TransactionKinds.TRANSFER_OUT, savings.name, date, hour = 10))
                    add(line(savings, SAVED, TransactionKinds.TRANSFER_IN, regular.name, date, hour = 10))
                }
            }
        }
    }

    private fun MutableList<TransactionResponse>.addLoan(loan: DemoLoan) {
        add(line(regular, loan.amountMinor, TransactionKinds.LOAN_PAYOUT, BANK_NAME, loan.startedOn, hour = 11))
        loan.paid(today).forEach {
            add(line(regular, -it.amountMinor, TransactionKinds.LOAN_PAYMENT, BANK_NAME, it.dueOn, hour = 8))
        }
    }

    private fun purchase(account: AccountResponse, date: LocalDate, merchant: Merchant): TransactionResponse {
        val amountMinor = random.nextLong(merchant.minMinor, merchant.maxMinor + 1)
        val hour = random.nextInt(FIRST_SHOPPING_HOUR, LAST_SHOPPING_HOUR + 1)
        return line(account, -amountMinor, TransactionKinds.CARD_PAYMENT, merchant.name, date, hour)
            .copy(cardId = cardId(account), categoryKey = merchant.categoryKey)
    }

    private fun payment(payment: PaymentResponse) = TransactionResponse(
        id = "demo-line-${payment.id}",
        accountId = payment.accountId,
        amountMinor = -payment.amountMinor,
        kind = TransactionKinds.PAYMENT_OUT,
        title = payment.recipientName,
        occurredAt = payment.sentAt,
        version = 0,
        paymentId = payment.id,
        status = payment.status,
        purpose = payment.purpose,
    )

    private fun refund(payment: PaymentResponse) = payment(payment).copy(
        id = "demo-line-${payment.id}-refund",
        amountMinor = payment.amountMinor,
        kind = TransactionKinds.REFUND,
        occurredAt = checkNotNull(payment.settledAt),
    )

    private fun sale(order: OrderResponse) = TransactionResponse(
        id = "demo-line-${order.id}",
        accountId = accounts.first { it.currency == order.currency }.id,
        amountMinor = order.priceMinor,
        kind = TransactionKinds.PAYMENT_IN,
        title = order.personName,
        occurredAt = order.createdAt,
        version = 0,
    )

    private fun tickets(bought: DemoBoughtOrder) = TransactionResponse(
        id = "demo-line-${bought.order.id}",
        accountId = regular.id,
        amountMinor = -bought.order.totalMinor,
        kind = TransactionKinds.CARD_PAYMENT,
        title = bought.order.event.title,
        occurredAt = bought.paidAt.toEpochMilliseconds(),
        version = 0,
        cardId = cardId(regular),
        categoryKey = bought.order.event.categoryKey,
    )

    private var lineCount = 0

    private fun line(
        account: AccountResponse,
        amountMinor: Long,
        kind: String,
        title: String,
        date: LocalDate,
        hour: Int,
    ) = TransactionResponse(
        id = "demo-line-${lineCount++}",
        accountId = account.id,
        amountMinor = amountMinor,
        kind = kind,
        title = title,
        // A time that a clock change skipped takes the offset from before it, as a person would read the clock.
        occurredAt = LocalDateTime(date, LocalTime(hour, random.nextInt(60)))
            .toInstant(timeZone, TransitionHandler.USE_OFFSET_BEFORE)
            .toEpochMilliseconds(),
        version = 0,
    )

    private fun List<Merchant>.pick(): Merchant {
        var roll = random.nextInt(sumOf { it.weight })
        return first { merchant -> (roll < merchant.weight).also { roll -= merchant.weight } }
    }

    /** The balance comes from the lines. */
    private fun account(id: String, name: String, currency: String, number: String) = AccountResponse(
        id = demoAccountId(id),
        kind = AccountKinds.CURRENT,
        name = name,
        iban = Iban.of("UA", PLAZA_BANK + number).value,
        currency = currency,
        balanceMinor = 0,
    )

    private fun cardId(account: AccountResponse) = "${account.id}-card"

    private fun card(
        account: AccountResponse,
        network: String,
        number: String,
        cvv: String,
        expiryMonth: Int,
        years: Int,
    ) = CardResponse(
        id = cardId(account),
        accountId = account.id,
        network = network,
        number = plazaCard(network, number),
        expiryMonth = expiryMonth,
        expiryYear = today.year + years,
        cvv = cvv,
        holder = "OLENA KOVAL",
        isFrozen = false,
    )

    private companion object {
        const val SEED = 2026
        const val HISTORY_DAYS = 120
        const val OPENING_HOUR = 9
        const val SAVING_DAY = 6
        const val SAVED = 8_000_00L
        const val FIRST_SHOPPING_HOUR = 8
        const val LAST_SHOPPING_HOUR = 21
    }
}

internal const val BANK_NAME = "Plaza Bank"
internal const val REGULAR = "regular"
internal const val EUROS = "euros"

internal fun demoAccountId(key: String) = "demo-$key"

/** @property categoryKey one of the Budget's preset keys. [weight]: how often it is picked. */
private class Merchant(
    val name: String,
    val categoryKey: String,
    val minMinor: Long,
    val maxMinor: Long,
    val weight: Int = 1,
)

private val utilities = Merchant("City Utilities", "housing", 2_800_00, 3_600_00)

private val hryvniaMerchants = listOf(
    Merchant("Green Basket", "groceries", 150_00, 1_800_00, weight = 5),
    Merchant("Daily Market", "groceries", 80_00, 900_00, weight = 4),
    Merchant("Bean & Leaf Café", "dining", 60_00, 280_00, weight = 4),
    Merchant("Pizza Corner", "dining", 250_00, 900_00, weight = 2),
    Merchant("City Metro", "transport", 8_00, 30_00, weight = 4),
    Merchant("City Taxi", "transport", 120_00, 450_00, weight = 2),
    Merchant("Pharmacy Plus", "health", 90_00, 1_200_00),
    Merchant("Cinema Hall", "entertainment", 180_00, 500_00),
    Merchant("StreamBox", "entertainment", 199_00, 199_00),
    Merchant("Book Nook", "shopping", 250_00, 900_00),
    Merchant("Home Goods", "shopping", 300_00, 2_500_00),
)

private val euroMerchants = listOf(
    Merchant("Airport Café", "dining", 4_50, 18_00, weight = 2),
    Merchant("Corner Bistro", "dining", 12_00, 55_00, weight = 2),
    Merchant("Rail Tickets", "transport", 19_00, 89_00),
    Merchant("Museum Shop", "shopping", 8_00, 45_00),
)
