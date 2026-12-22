package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.github.patrikstar.plaza.feature.kyc.contract.KycSignal
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/** The identity check (ADR-037). Every write can be repeated: an app that never got the answer sends it again. */
internal class KycService(
    private val store: KycStore,
    private val firstAccount: FirstAccount,
    private val live: LiveConnections,
    private val clock: Clock,
) {
    suspend fun application(userId: UUID): ApplicationResponse = store.transaction { find(userId) }?.toResponse()
        ?: ApplicationResponse(ApplicationStatuses.DRAFT, details = ApplicationDetails())

    suspend fun saveDraft(userId: UUID, details: ApplicationDetails) {
        val draft = details.trimmed().also { it.requireStorable() }
        store.transaction {
            addDraft(userId)
            val saved = lock(userId)?.takeIf { it.isEditable } ?: throw notEditable()
            update(saved.copy(status = ApplicationStatuses.DRAFT, details = draft, rejection = null))
        }
        live.send(userId, KycSignal.CHANGED)
    }

    suspend fun submit(userId: UUID) {
        val isSent = store.transaction {
            addDraft(userId)
            val saved = lock(userId)?.takeIf { it.isEditable } ?: return@transaction false
            saved.details.requireComplete(today = LocalDate.now(clock.withZone(ZoneOffset.UTC)))
            val reviewEndsAt = clock.millis() + REVIEW_TIME.inWholeMilliseconds
            update(saved.copy(status = ApplicationStatuses.IN_REVIEW, rejection = null, reviewEndsAt = reviewEndsAt))
            true
        }
        if (isSent) live.send(userId, KycSignal.CHANGED)
    }

    /** Answers the applications whose time has come. */
    suspend fun reviewDue() {
        for (application in store.transaction { dueForReview(clock.millis()) }) {
            val isApproved = !application.details.isRejectedInSandbox
            // Before the answer is saved: if the server stops in between, the next try finds the application and the
            // account, and only the answer is left to do.
            if (isApproved) application.openAccount()
            store.transaction {
                // Another server may have been faster, or the person deleted their account.
                lock(application.userId)?.takeIf { it.status == ApplicationStatuses.IN_REVIEW }?.let { current ->
                    update(if (isApproved) current.approved() else current.rejected())
                }
            }
            live.send(application.userId, KycSignal.CHANGED)
        }
    }

    private suspend fun ApplicationRecord.openAccount() = firstAccount.open(
        userId = userId,
        id = id,
        currency = checkNotNull(details.currency),
        holderName = "${details.firstName} ${details.lastName}",
    )

    private fun ApplicationRecord.toResponse() = ApplicationResponse(status, rejection, details)

    private fun ApplicationRecord.approved() = copy(
        status = ApplicationStatuses.APPROVED,
        details = details.withNumbers { it?.takeLast(ApplicationResponse.VISIBLE_DIGITS) },
    )

    private fun ApplicationRecord.rejected() = copy(
        status = ApplicationStatuses.REJECTED,
        rejection = ApplicationResponse.REJECTION_DOCUMENT,
        details = details.withNumbers { null },
    )

    private companion object {
        val REVIEW_TIME = 3.seconds
    }
}

/**
 * Nobody checks documents here. As in payment sandboxes, the number decides what happens: with four zeros at its end the
 * document isn't confirmed.
 */
private val ApplicationDetails.isRejectedInSandbox: Boolean get() = documentNumber.orEmpty().endsWith("0000")

private fun notEditable() = ApiException(
    HttpStatusCode.Conflict,
    KycApiErrorCodes.NOT_EDITABLE,
    "The application is being checked or was approved",
)
