package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.shared.kernel.CardNumber
import io.github.patrikstar.plaza.shared.kernel.Iban
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Another user of Plaza: someone to chat with, and to send money to. */
internal class DemoPerson(key: String, val name: String, val currencies: List<String>) {
    val id = "demo-$key"
    val email = "$key@plaza.example"
}

internal val demoMarta = DemoPerson("marta", "Marta Shevchenko", listOf("UAH", "EUR"))
internal val demoDanylo = DemoPerson("danylo", "Danylo Bondar", listOf("UAH"))
internal val demoKateryna = DemoPerson("kateryna", "Kateryna Moroz", listOf("UAH"))

/** They only sell things: the user meets them in the marketplace (ADR-050). */
internal val demoMarko = DemoPerson("marko", "Marko Lysenko", listOf("UAH", "EUR"))
internal val demoSofia = DemoPerson("sofia", "Sofia Tkachenko", listOf("UAH", "EUR"))
internal val demoPeople = listOf(demoMarta, demoDanylo, demoKateryna, demoMarko, demoSofia)

/** Money in the chats a demo starts with: sent, asked of me, and asked by me. */
internal val demoSentToMarta = PersonTransferResponse(
    id = "demo-money-marta",
    kind = PersonTransferKinds.SENT,
    payerId = DEMO_USER,
    receiverId = demoMarta.id,
    amountMinor = 350_00,
    currency = "UAH",
    status = PersonTransferStatuses.COMPLETED,
)
internal val demoAskedByDanylo = PersonTransferResponse(
    id = "demo-money-danylo",
    kind = PersonTransferKinds.REQUEST,
    payerId = DEMO_USER,
    receiverId = demoDanylo.id,
    amountMinor = 400_00,
    currency = "UAH",
    status = PersonTransferStatuses.OPEN,
)
internal val demoAskedOfKateryna = PersonTransferResponse(
    id = "demo-money-kateryna",
    kind = PersonTransferKinds.REQUEST,
    payerId = demoKateryna.id,
    receiverId = DEMO_USER,
    amountMinor = 120_00,
    currency = "UAH",
    status = PersonTransferStatuses.OPEN,
)
internal val demoPersonTransfers = listOf(demoSentToMarta, demoAskedByDanylo, demoAskedOfKateryna)

/** How long ago the chat with Marta ended, with the money I sent. */
internal val MARTA_CHAT_ENDED = 3.hours

/** The payment behind [demoSentToMarta], which the account's history has too. */
internal fun demoPayments(now: Instant): List<PaymentResponse> {
    val sentAt = (now - MARTA_CHAT_ENDED).toEpochMilliseconds()
    return listOf(
        PaymentResponse(
            id = demoSentToMarta.id,
            accountId = demoAccountId(REGULAR),
            recipientName = demoMarta.name,
            recipient = RecipientAccountDto(RecipientAccountDto.KIND_PERSON, demoMarta.id),
            amountMinor = demoSentToMarta.amountMinor,
            currency = demoSentToMarta.currency,
            status = PaymentStatuses.COMPLETED,
            sentAt = sentAt,
            settledAt = sentAt,
        ),
    )
}

/** The last one's account is closed: a payment there comes back. */
internal fun demoRecipients(now: Instant): List<RecipientResponse> {
    fun recipient(name: String, account: RecipientAccountDto, daysAgo: Int) =
        RecipientResponse(name, account, lastUsedAt = (now - daysAgo.days).toEpochMilliseconds())
    return listOf(
        recipient(demoMarta.name, ukrainianIban("3220010000026201234509876"), daysAgo = 2),
        recipient(
            demoDanylo.name,
            RecipientAccountDto(RecipientAccountDto.KIND_CARD, CardNumber.of("537541098765432").digits),
            daysAgo = 6,
        ),
        recipient(
            "Lena Schmidt",
            RecipientAccountDto(RecipientAccountDto.KIND_IBAN, "DE89370400440532013000"),
            daysAgo = 21,
        ),
        recipient("Taras Melnyk", ukrainianIban("3052990000026209876540000"), daysAgo = 40),
    )
}

private fun ukrainianIban(number: String) =
    RecipientAccountDto(RecipientAccountDto.KIND_IBAN, Iban.of("UA", number).value)
