package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.feature.banking.database.BankingAccountEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingCardEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingRecipientEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.domain.CardNetwork
import io.github.patrikstar.plaza.feature.banking.domain.CardNumber
import io.github.patrikstar.plaza.feature.banking.domain.Iban
import io.github.patrikstar.plaza.feature.banking.domain.TransactionKind
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.random.Random
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * The demo bank (ADR-029): three accounts, two cards and about four months of history ending now, so the app has
 * something to show on its first open. Made from a fixed random seed: every install gets the same story, moved to its
 * own dates. Every balance stays positive on every day.
 */
internal class DemoBankingData private constructor(
    val accounts: List<BankingAccountEntity>,
    val cards: List<BankingCardEntity>,
    val transactions: List<BankingTransactionEntity>,
    val recipients: List<BankingRecipientEntity>,
) {
    companion object {
        const val HISTORY_DAYS: Int = 120
        private const val SEED = 2026

        /** A kept recipient whose account the simulated recipient's bank knows as closed (ADR-030). */
        val CLOSED_ACCOUNT_IBAN: String = Iban.of("UA", "3052990000026209876543210").value

        fun create(now: Instant, timeZone: TimeZone, newId: () -> String): DemoBankingData =
            Builder(now, timeZone, newId).build()
    }

    private class Builder(private val now: Instant, private val timeZone: TimeZone, private val newId: () -> String) {
        private val random = Random(SEED)
        private val today = now.toLocalDateTime(timeZone).date
        private val transactions = mutableListOf<BankingTransactionEntity>()

        private val everyday = account("Everyday", "UA903052992990004149123456789", Currency.UAH, position = 0)
        private val travel = account("Travel", "UA373220010000026205301234567", Currency.EUR, position = 1)
        private val savings = account("Savings", "UA213223130000026007233566001", Currency.UAH, position = 2)

        private val visa = card(everyday, CardNetwork.Visa, "414950123456482", expiryYears = 3, month = 8, "417", 0)
        private val mastercard =
            card(travel, CardNetwork.Mastercard, "531204987654193", expiryYears = 2, month = 3, "582", 1)

        fun build(): DemoBankingData {
            val firstDay = today.minus(HISTORY_DAYS, DateTimeUnit.DAY)
            income(everyday, firstDay, OPENING_HOUR, 25_000_00, BANK_NAME)
            income(travel, firstDay, OPENING_HOUR, 1_200_00, BANK_NAME)
            income(savings, firstDay, OPENING_HOUR, 150_000_00, BANK_NAME)

            for (daysAgo in HISTORY_DAYS - 1 downTo 0) {
                val date = today.minus(daysAgo, DateTimeUnit.DAY)
                monthly(date)
                repeat(random.nextInt(1, 4)) { payment(visa, everyday, date, uahMerchants) }
                if (random.nextInt(4) == 0) payment(mastercard, travel, date, eurMerchants)
            }
            return DemoBankingData(
                listOf(everyday, travel, savings),
                listOf(visa, mastercard),
                transactions,
                recipients(),
            )
        }

        /** People paid before, so the send screen isn't empty; Taras's account is closed: a payment there bounces. */
        private fun recipients(): List<BankingRecipientEntity> = listOf(
            recipient("Olena Kovalenko", "iban", Iban.of("UA", "3220010000026201234509876").value, daysAgo = 2),
            recipient("Andrii Melnyk", "card", withLuhnCheckDigit("537541098765432"), daysAgo = 6),
            recipient("Lena Schmidt", "iban", "DE89370400440532013000", daysAgo = 21),
            recipient("Taras Bondar", "iban", CLOSED_ACCOUNT_IBAN, daysAgo = 40),
        )

        private fun recipient(name: String, kind: String, value: String, daysAgo: Int) = BankingRecipientEntity(
            id = newId(),
            name = name,
            accountKind = kind,
            accountValue = value,
            lastUsedAt = now.toEpochMilliseconds() - daysAgo * MILLIS_PER_DAY,
        )

        private fun monthly(date: LocalDate) {
            when (date.day) {
                1 -> income(savings, date, hour = 6, 1_250_00, BANK_NAME)
                5 -> income(everyday, date, hour = 10, 62_000_00, "Plaza Labs")
                10 -> payment(visa, everyday, date, listOf(utilities))
                20 -> income(travel, date, hour = 12, 450_00, "Northwind Studio")
            }
        }

        private fun income(account: BankingAccountEntity, date: LocalDate, hour: Int, amountMinor: Long, from: String) {
            add(account, amountMinor, TransactionKind.Income, from, categoryKey = null, cardId = null, date, hour)
        }

        private fun payment(
            card: BankingCardEntity,
            account: BankingAccountEntity,
            date: LocalDate,
            from: List<Merchant>,
        ) {
            val merchant = from.pick()
            val amountMinor = random.nextLong(merchant.minMinor, merchant.maxMinor + 1)
            val hour = random.nextInt(FIRST_SHOPPING_HOUR, LAST_SHOPPING_HOUR + 1)
            add(
                account,
                -amountMinor,
                TransactionKind.CardPayment,
                merchant.name,
                merchant.categoryKey,
                card.id,
                date,
                hour,
            )
        }

        @Suppress("LongParameterList") // One ledger line: every column has to come from somewhere.
        private fun add(
            account: BankingAccountEntity,
            amountMinor: Long,
            kind: TransactionKind,
            title: String,
            categoryKey: String?,
            cardId: String?,
            date: LocalDate,
            hour: Int,
        ) {
            // A time a clock change skipped takes the offset from before it, as a person would read the clock.
            val occurredAt = LocalDateTime(date, LocalTime(hour, random.nextInt(60)))
                .toInstant(timeZone, TransitionHandler.USE_OFFSET_BEFORE)
            // Today's story ends now: nothing in the future.
            if (occurredAt > now) return
            transactions += BankingTransactionEntity(
                id = newId(),
                accountId = account.id,
                amountMinor = amountMinor,
                kind = kind.key,
                title = title,
                searchText = SearchText.of(title),
                categoryKey = categoryKey,
                cardId = cardId,
                transferId = null,
                occurredAt = occurredAt.toEpochMilliseconds(),
            )
        }

        private fun List<Merchant>.pick(): Merchant {
            var roll = random.nextInt(sumOf { it.weight })
            return first { merchant -> (roll < merchant.weight).also { roll -= merchant.weight } }
        }

        private fun account(name: String, iban: String, currency: Currency, position: Int) = BankingAccountEntity(
            id = newId(),
            name = name,
            iban = iban,
            currencyCode = currency.code,
            currencyFractionDigits = currency.fractionDigits,
            position = position,
        )

        @Suppress("LongParameterList") // A card's printed fields.
        private fun card(
            account: BankingAccountEntity,
            network: CardNetwork,
            first15Digits: String,
            expiryYears: Int,
            month: Int,
            cvv: String,
            position: Int,
        ) = BankingCardEntity(
            id = newId(),
            accountId = account.id,
            network = network.key,
            number = withLuhnCheckDigit(first15Digits),
            expiryMonth = month,
            expiryYear = today.year + expiryYears,
            cvv = cvv,
            holder = CARD_HOLDER,
            isFrozen = false,
            position = position,
        )
    }
}

/** A merchant of the demo bank: [categoryKey] is a Budget preset key; [weight] how often it is picked. */
private class Merchant(
    val name: String,
    val categoryKey: String,
    val minMinor: Long,
    val maxMinor: Long,
    val weight: Int = 1,
)

private val uahMerchants = listOf(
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

private val utilities = Merchant("City Utilities", "housing", 2_800_00, 3_600_00)

private val eurMerchants = listOf(
    Merchant("Airport Café", "dining", 4_50, 18_00, weight = 2),
    Merchant("Corner Bistro", "dining", 12_00, 55_00, weight = 2),
    Merchant("Rail Tickets", "transport", 19_00, 89_00),
    Merchant("Museum Shop", "shopping", 8_00, 45_00),
)

private const val BANK_NAME = "Plaza Bank"
private const val CARD_HOLDER = "PLAZA CUSTOMER"
private const val OPENING_HOUR = 9
private const val FIRST_SHOPPING_HOUR = 8
private const val LAST_SHOPPING_HOUR = 21

private const val MILLIS_PER_DAY = 86_400_000L

/** Appends the digit that makes [digits] pass the Luhn check. */
internal fun withLuhnCheckDigit(digits: String): String =
    (0..9).map { digits + it }.first { CardNumber.isLuhnValid(it) }
