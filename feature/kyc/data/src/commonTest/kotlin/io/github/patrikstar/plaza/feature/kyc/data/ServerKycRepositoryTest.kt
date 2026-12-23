package io.github.patrikstar.plaza.feature.kyc.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.DocumentTypes
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.github.patrikstar.plaza.feature.kyc.contract.KycRules
import io.github.patrikstar.plaza.feature.kyc.contract.PhotoKinds
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationRules
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.KycErrorCodes
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ServerKycRepositoryTest {

    private val server = FakeKycServer()
    private val user = MutableStateFlow<String?>("olena")
    private val repository = ServerKycRepository(
        server,
        object : CurrentUser {
            override val id = user
        },
    )

    @Test
    fun aDraftComesBackAsItWasSaved() = runTest {
        val details = PersonDetails(
            firstName = "Olena",
            lastName = "Koval",
            birthDate = LocalDate(1990, 12, 31),
            taxNumber = "1234567890",
            documentType = DocumentType.Passport,
            documentNumber = "AB123456",
            documentExpiresOn = LocalDate(2030, 1, 2),
            city = "Lviv",
            street = "Rynok 1",
            postalCode = "79000",
            currency = Currency.EUR,
        )
        repository.observeApplication().test {
            assertEquals(PersonDetails(), awaitItem().details)

            repository.saveDraft(details)

            assertEquals(details, awaitItem().details)
            assertEquals("1990-12-31", server.details.birthDate)
        }
    }

    @Test
    fun theCountryComesFromTheServerAndIsNotSentBack() = runTest {
        server.details = ApplicationDetails(country = "DE")
        val details = repository.observeApplication().first().details
        assertEquals(Country.DE, details.country)

        repository.saveDraft(details)

        assertEquals(null, server.details.country)
    }

    @Test
    fun theFirstLoadFailsWithItsCode() = runTest {
        server.failure = AppError(ClientErrorCodes.NO_CONNECTION)

        repository.observeApplication().test {
            assertEquals(ClientErrorCodes.NO_CONNECTION, AppError.from(awaitError()).code)
        }
    }

    @Test
    fun theAnswerOfTheBankComesByItself() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.run() }
        repository.status.test {
            assertEquals(IdentityStatus.Unconfirmed, awaitItem())

            repository.submit()
            assertEquals(IdentityStatus.InReview, awaitItem())

            server.status = ApplicationStatuses.APPROVED
            server.signal()
            assertEquals(IdentityStatus.Confirmed, awaitItem())
        }
    }

    @Test
    fun anOvertakenAnswerIsIgnored() = runTest(UnconfinedTestDispatcher()) {
        repository.observeApplication().test {
            assertEquals(ApplicationStatus.Draft, awaitItem().status)

            val slow = CompletableDeferred<Unit>()
            server.beforeNextAnswer = { slow.await() }
            val submitting = launch { repository.submit() }
            server.status = ApplicationStatuses.APPROVED
            repository.saveDraft(PersonDetails())
            assertEquals(ApplicationStatus.Approved, awaitItem().status)

            slow.complete(Unit)
            submitting.join()
            expectNoEvents()
        }
    }

    @Test
    fun theNextUserSeesNothingOfThePreviousOne() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.run() }
        server.status = ApplicationStatuses.APPROVED
        server.signal()
        repository.status.test {
            assertEquals(IdentityStatus.Confirmed, awaitItem())

            user.value = null
            server.status = ApplicationStatuses.DRAFT
            user.value = "taras"

            assertEquals(IdentityStatus.Unconfirmed, awaitItem())
        }
    }

    @Test
    fun aPhotoThatWasSentShowsUpInTheApplication() = runTest {
        repository.observeApplication().test {
            assertEquals(emptySet(), awaitItem().photos)
            server.photos += "something newer"

            repository.savePhoto(PhotoKind.Selfie, byteArrayOf(1)).getOrThrow()

            assertEquals(setOf(PhotoKind.Selfie), awaitItem().photos)
        }
    }

    @Test
    fun theRulesAreTheServersRules() {
        assertEquals(KycRules.MIN_AGE_YEARS, ApplicationRules.MIN_AGE_YEARS)
        assertEquals(KycRules.MAX_TEXT_LENGTH, ApplicationRules.MAX_TEXT_LENGTH)
        assertEquals(KycRules.MAX_POSTAL_CODE_LENGTH, ApplicationRules.MAX_POSTAL_CODE_LENGTH)
        assertEquals(KycRules.TAX_NUMBER_LENGTH, ApplicationRules.TAX_NUMBER_LENGTH)
        assertEquals(KycRules.CURRENCIES, ApplicationRules.CURRENCIES.map { it.code })
        assertEquals(KycApiErrorCodes.NOT_EDITABLE, KycErrorCodes.NOT_EDITABLE)
        val photos =
            mapOf(DocumentType.IdCard to DocumentTypes.ID_CARD, DocumentType.Passport to DocumentTypes.PASSPORT)
        photos.forEach { (type, sent) ->
            assertEquals(
                PhotoKinds.neededFor(sent).toSet(),
                ApplicationRules.photosWith(type).map {
                    it.toDto()
                }.toSet(),
            )
        }
    }
}

private class FakeKycServer : KycServer {
    var status = ApplicationStatuses.DRAFT
    var details = ApplicationDetails()
    var failure: AppError? = null
    val photos = mutableListOf<String>()

    /** Runs once, after the next answer was made and before it arrives. */
    var beforeNextAnswer: suspend () -> Unit = {}
    private var onChange: suspend () -> Unit = {}

    override suspend fun application(): Outcome<ApplicationResponse> {
        val answer = ApplicationResponse(status, details = details, photos = photos.toList())
        val hook = beforeNextAnswer
        beforeNextAnswer = {}
        hook()
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(answer)
    }

    override suspend fun saveDraft(details: ApplicationDetails): Outcome<Unit> {
        this.details = details
        return Outcome.Success(Unit)
    }

    override suspend fun savePhoto(kind: String, jpeg: ByteArray): Outcome<Unit> {
        photos += kind
        return Outcome.Success(Unit)
    }

    override suspend fun submit(): Outcome<Unit> {
        status = ApplicationStatuses.IN_REVIEW
        return Outcome.Success(Unit)
    }

    override suspend fun listen(onChange: suspend () -> Unit) {
        this.onChange = onChange
        onChange()
        awaitCancellation()
    }

    suspend fun signal() = onChange()
}
