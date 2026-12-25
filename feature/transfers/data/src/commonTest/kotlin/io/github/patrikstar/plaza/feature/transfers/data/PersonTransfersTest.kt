package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferKind
import io.github.patrikstar.plaza.feature.transfers.api.TransferStatus
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferKinds
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferStatuses
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRejection
import io.github.patrikstar.plaza.feature.transfers.domain.TransferKey
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Money between me and other users, as a chat shows it. */
class PersonTransfersTest {

    private val bank = TransfersFixture()
    private val repository = bank.repository

    @AfterTest
    fun close() {
        bank.database.close()
    }

    private suspend fun transfer(id: String) = repository.observeAll().first()[TransferId(id)]

    private fun asked(id: String, status: String = PersonTransferStatuses.OPEN) = PersonTransferResponse(
        id = id,
        kind = PersonTransferKinds.REQUEST,
        payerId = FakeTransfersServer.ME,
        receiverId = "danylo",
        amountMinor = 350_00,
        currency = "UAH",
        status = status,
    )

    @Test
    fun myRequestShowsBeforeTheCallReturns() = runTest {
        repository.requestMoney(MoneyRequest(TransferKey("r1"), "danylo", uah(350_00))).getOrThrow()

        val expected = TransferSummary(TransferKind.Request, uah(350_00), isPayerMe = false, TransferStatus.Open)
        assertEquals(expected, transfer("r1"))

        repository.cancel(TransferId("r1")).getOrThrow()
        assertEquals(TransferStatus.Cancelled, transfer("r1")?.status)
    }

    @Test
    fun aRequestToMeCanBeDeclined() = runTest {
        bank.server.put(asked("r1"))
        bank.sync.refresh().getOrThrow()
        assertEquals(true, transfer("r1")?.isPayerMe)

        repository.decline(TransferId("r1")).getOrThrow()

        assertEquals(TransferStatus.Declined, transfer("r1")?.status)
    }

    @Test
    fun whenTheOtherWasFasterTheirAnswerShows() = runTest {
        bank.server.put(asked("r1"))
        bank.sync.refresh().getOrThrow()
        bank.server.answerRequest("r1", PersonTransferStatuses.CANCELLED)
        bank.server.writeFailure = AppError(TransfersErrorCodes.REQUEST_CLOSED)

        val outcome = repository.decline(TransferId("r1"))

        assertEquals(TransfersErrorCodes.REQUEST_CLOSED, assertIs<Outcome.Failure>(outcome).error.code)
        assertEquals(TransferStatus.Cancelled, transfer("r1")?.status)
    }

    @Test
    fun whatThisAppDoesNotKnowIsLeftOut() = runTest {
        bank.server.put(asked("r1", status = "disputed"))
        bank.sync.refresh().getOrThrow()

        assertNull(transfer("r1"))
    }

    @Test
    fun nothingIsWrittenAfterASignOut() = runTest {
        bank.server.put(asked("r1"))
        bank.server.whileAnswering = { bank.user.value = null }

        bank.sync.refresh().getOrThrow()

        assertNull(bank.dao.syncedVersion())
        assertTrue(repository.observeAll().first().isEmpty())
    }

    @Test
    fun anAnswerThatIsAlreadyOldIsThrownAway() = runTest {
        bank.server.put(asked("r1"))
        bank.server.whileAnswering = {
            bank.server.answerRequest("r1", PersonTransferStatuses.COMPLETED)
            bank.sync.refresh().getOrThrow()
        }

        bank.sync.refresh().getOrThrow()

        assertEquals(TransferStatus.Completed, transfer("r1")?.status)
    }

    @Test
    fun theAppSpeaksTheServersLanguage() {
        assertEquals(TransfersApiErrorCodes.REQUEST_CLOSED, TransfersErrorCodes.REQUEST_CLOSED)
        assertEquals(TransfersApiErrorCodes.HOLD_REFUSED, TransfersErrorCodes.HOLD_REFUSED)
        assertEquals(PaymentResponse.REJECTION_RETURNED, PaymentRejection.Returned.key)
        assertEquals(TransfersApiErrorCodes.RECIPIENT_CURRENCY, TransfersErrorCodes.RECIPIENT_CURRENCY)
        assertEquals(
            setOf(PersonTransferKinds.SENT, PersonTransferKinds.REQUEST),
            TransferKind.entries.map { it.key }.toSet(),
        )
        assertEquals(
            setOf(
                PersonTransferStatuses.OPEN,
                PersonTransferStatuses.COMPLETED,
                PersonTransferStatuses.DECLINED,
                PersonTransferStatuses.CANCELLED,
            ),
            TransferStatus.entries.map { it.key }.toSet(),
        )
    }
}
