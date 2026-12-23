package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.github.patrikstar.plaza.feature.kyc.contract.KycRules
import io.github.patrikstar.plaza.feature.kyc.contract.KycSignal
import io.github.patrikstar.plaza.feature.kyc.contract.PhotoKinds
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.RegisteredPerson
import io.github.patrikstar.plaza.server.common.RegisteredPersons
import io.github.patrikstar.plaza.server.common.notFound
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
    private val registered: RegisteredPersons,
    private val live: LiveConnections,
    private val clock: Clock,
) {
    /**
     * One that wasn't begun starts with what the person said at sign-up. The country is the profile's until the
     * application is sent, so it can't differ from it (ADR-044).
     */
    suspend fun application(userId: UUID): ApplicationResponse {
        val person = registered.find(userId)
        return store.transaction {
            find(userId)?.run {
                val shown = if (isEditable) details.withCountry(person?.country?.code) else details
                ApplicationResponse(status, rejection, shown, photoKinds(userId))
            }
        } ?: ApplicationResponse(ApplicationStatuses.DRAFT, details = person.toDetails())
    }

    suspend fun saveDraft(userId: UUID, details: ApplicationDetails) {
        val draft = details.trimmed().withCountry(null).also { it.requireStorable() }
        store.transaction {
            addDraft(userId)
            val saved = lock(userId)?.takeIf { it.isEditable } ?: throw notEditable()
            if (draft.documentType != saved.details.documentType) deletePhotos(userId, PhotoKinds.OF_DOCUMENT)
            update(saved.copy(status = ApplicationStatuses.DRAFT, details = draft, rejection = null))
        }
        live.send(userId, KycSignal.CHANGED)
    }

    /** Doesn't look at what is on the photo: the check is simulated. */
    suspend fun savePhoto(userId: UUID, kind: String, jpeg: ByteArray) {
        if (kind !in PhotoKinds.ALL) throw notFound("This kind of photo")
        if (jpeg.size > KycRules.MAX_PHOTO_BYTES) throw photoTooLarge()
        if (!jpeg.isJpeg) throw photoUnreadable()
        store.transaction {
            addDraft(userId)
            lock(userId)?.takeIf { it.isEditable } ?: throw notEditable()
            replacePhoto(userId, kind, jpeg)
        }
        live.send(userId, KycSignal.CHANGED)
    }

    suspend fun submit(userId: UUID) {
        val country = registered.find(userId)?.country?.code
        val isSent = store.transaction {
            addDraft(userId)
            val saved = lock(userId)?.takeIf { it.isEditable } ?: return@transaction false
            val today = LocalDate.now(clock.withZone(ZoneOffset.UTC))
            val details = saved.details.withCountry(country)
            requireComplete(details, photoKinds(userId), today)
            val reviewEndsAt = clock.millis() + REVIEW_TIME.inWholeMilliseconds
            update(
                saved.copy(
                    status = ApplicationStatuses.IN_REVIEW,
                    details = details,
                    rejection = null,
                    reviewEndsAt = reviewEndsAt,
                ),
            )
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
                    deletePhotos(current.userId, PhotoKinds.ALL)
                }
            }
            live.send(application.userId, KycSignal.CHANGED)
        }
    }

    private suspend fun ApplicationRecord.openAccount() = firstAccount.open(
        userId = userId,
        id = id,
        currency = checkNotNull(details.currency),
    )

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

/** A name in other letters is left out: only the person knows how their document spells it. */
private fun RegisteredPerson?.toDetails() = ApplicationDetails(
    firstName = this?.firstName?.takeIf(::isLatinName),
    lastName = this?.lastName?.takeIf(::isLatinName),
    birthDate = this?.birthDate?.toString(),
    country = this?.country?.code,
)

/**
 * Nobody checks documents here. As in payment sandboxes, the number decides what happens: with four zeros at its end the
 * document isn't confirmed.
 */
private val ApplicationDetails.isRejectedInSandbox: Boolean get() = documentNumber.orEmpty().endsWith("0000")

private val ByteArray.isJpeg: Boolean
    get() = size > JPEG_START.size && JPEG_START.indices.all { this[it] == JPEG_START[it] }

/** The marker every JPEG begins with. */
private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

private fun photoTooLarge() = ApiException(
    HttpStatusCode.PayloadTooLarge,
    KycApiErrorCodes.PHOTO_TOO_LARGE,
    "A photo has more than ${KycRules.MAX_PHOTO_BYTES} bytes",
)

private fun photoUnreadable() =
    ApiException(HttpStatusCode.UnprocessableEntity, KycApiErrorCodes.PHOTO_UNREADABLE, "The photo isn't a JPEG")

private fun notEditable() = ApiException(
    HttpStatusCode.Conflict,
    KycApiErrorCodes.NOT_EDITABLE,
    "The application is being checked or was approved",
)
