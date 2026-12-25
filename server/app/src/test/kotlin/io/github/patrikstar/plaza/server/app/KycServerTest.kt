package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.accounts.contract.AccountChangesResponse
import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApiErrorCodes
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsRules
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.DocumentTypes
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.github.patrikstar.plaza.feature.kyc.contract.KycRules
import io.github.patrikstar.plaza.feature.kyc.contract.KycSignal
import io.github.patrikstar.plaza.feature.kyc.contract.PhotoKinds
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.close
import java.sql.DriverManager
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.testcontainers.postgresql.PostgreSQLContainer

/** The identity check on the real server and PostgreSQL, up to the first account. Needs Docker. */
class KycServerTest {

    @Test
    fun anApprovedPersonGetsTheirFirstAccount() = kyc { olena ->
        val empty = olena.application()
        assertEquals(ApplicationStatuses.DRAFT to null, empty.status to empty.details.taxNumber)

        olena.fillIn(details(firstName = " Olena "))
        val draft = olena.application()
        assertEquals(ApplicationStatuses.DRAFT to "Olena", draft.status to draft.details.firstName)

        repeat(2) { olena.submit().expect(HttpStatusCode.NoContent) }
        assertEquals(ApplicationStatuses.IN_REVIEW, olena.application().status)
        assertEquals(emptyList(), olena.bank().accounts)
        assertProblem(olena.save(details()), HttpStatusCode.Conflict, KycApiErrorCodes.NOT_EDITABLE)

        val approved = olena.answer()
        assertEquals(ApplicationStatuses.APPROVED to null, approved.status to approved.rejection)
        assertEquals("7890" to "6789", approved.details.taxNumber to approved.details.documentNumber)

        val bank = olena.bank()
        val account = bank.accounts.single()
        assertEquals(
            listOf(AccountKinds.CURRENT, "Currency account", "EUR"),
            listOf(account.kind, account.name, account.currency),
        )
        assertEquals(1_000_00, account.balanceMinor)
        assertEquals(0, bank.cards.size)

        olena.submit().expect(HttpStatusCode.NoContent)
        assertProblem(olena.save(details()), HttpStatusCode.Conflict, KycApiErrorCodes.NOT_EDITABLE)
        assertEquals(1, olena.bank().accounts.size)
    }

    @Test
    fun theFormStartsWithWhatSignUpAsked() = kyc { olena ->
        val details = olena.application().details
        assertEquals("Olena" to "Koval", details.firstName to details.lastName)
        assertEquals("1990-12-31" to "UA", details.birthDate to details.country)

        // Not in Latin letters: only the person knows how the document spells it.
        val taras = olena.signUp("Тарас", email = "taras@example.com").application().details
        assertEquals(null to "Koval", taras.firstName to taras.lastName)
    }

    @Test
    fun theProfileAndTheApplicationHaveTheSameCountry() = kyc { olena ->
        olena.fillIn(details())
        assertEquals("UA", olena.application().details.country)
        val socket = olena.connect()
        socket.nextText() // Listening.

        assertEquals(ProfileFields.ALL, olena.change(country = "DE").read<ProfileResponse>().editable)
        assertEquals(KycSignal.CHANGED, socket.nextText())
        socket.close()
        assertEquals("DE", olena.application().details.country)

        olena.submit().expect(HttpStatusCode.NoContent)
        assertEquals("DE", olena.answer().details.country)
        assertEquals(
            mapOf(ProfileFields.COUNTRY to ProfileApiErrorCodes.FIELD_LOCKED),
            olena.change(country = "FR").fieldErrors(),
        )
        val profile = olena.change(phone = "+48512345678").read<ProfileResponse>()
        assertEquals(listOf("DE", "+48512345678"), listOf(profile.country, profile.phone))
        assertEquals(listOf(ProfileFields.PHONE), profile.editable)
    }

    @Test
    fun aRejectedApplicationIsCorrectedAndSentAgain() = kyc { olena ->
        olena.fillIn(details(documentNumber = "123450000"))
        olena.submit().expect(HttpStatusCode.NoContent)

        val rejected = olena.answer()
        assertEquals(
            ApplicationStatuses.REJECTED to ApplicationResponse.REJECTION_DOCUMENT,
            rejected.status to rejected.rejection,
        )
        assertEquals("Olena", rejected.details.firstName)
        assertNull(rejected.details.taxNumber)
        assertNull(rejected.details.documentNumber)
        assertEquals(emptyList(), olena.bank().accounts)
        // The numbers are erased, so it can't be sent as it is.
        val photos = PhotoKinds.ALL.map { "photos.$it" }
        assertEquals(setOf("taxNumber", "documentNumber") + photos, olena.submit().fieldErrors().keys)

        olena.fillIn(details())
        val draft = olena.application()
        assertEquals(ApplicationStatuses.DRAFT to null, draft.status to draft.rejection)
        olena.submit().expect(HttpStatusCode.NoContent)
        assertEquals(ApplicationStatuses.APPROVED, olena.answer().status)
        assertEquals(1, olena.bank().accounts.size)
    }

    @Test
    fun onlyACompleteAndValidDraftCanBeSent() = kyc { olena ->
        // All but the country, which the profile has.
        val missing = olena.submit().fieldErrors()
        assertEquals(setOf(ValidationCodes.REQUIRED), missing.values.toSet())
        assertEquals(11 + PhotoKinds.ALL.size, missing.size)

        val today = LocalDate.now()
        val wrong = ApplicationDetails(
            firstName = "\u041e\u043b\u0435\u043d\u0430",
            lastName = "K0val",
            birthDate = today.minusYears(18).plusDays(2).toString(),
            taxNumber = "123",
            documentType = DocumentTypes.PASSPORT,
            documentNumber = "123456789",
            documentExpiresOn = today.minusDays(2).toString(),
            country = "UA",
            city = "Lviv",
            street = "Rynok 1",
            postalCode = "1234567890123",
            currency = "GBP",
        )
        // A draft may be wrong: the person isn't done.
        olena.save(wrong).expect(HttpStatusCode.NoContent)
        assertEquals(
            mapOf(
                "firstName" to ValidationCodes.INVALID_FORMAT,
                "lastName" to ValidationCodes.INVALID_FORMAT,
                "birthDate" to KycApiErrorCodes.TOO_YOUNG,
                "taxNumber" to ValidationCodes.INVALID_FORMAT,
                "documentNumber" to ValidationCodes.INVALID_FORMAT,
                "documentExpiresOn" to KycApiErrorCodes.DOCUMENT_EXPIRED,
                "postalCode" to ValidationCodes.TOO_LONG,
                "currency" to ValidationCodes.INVALID_FORMAT,
            ),
            olena.submit().fieldErrors().filterKeys { !it.startsWith("photos.") },
        )
        assertEquals(
            mapOf("city" to ValidationCodes.TOO_LONG, "street" to ValidationCodes.INVALID_FORMAT),
            olena.save(ApplicationDetails(city = "a".repeat(71), street = "a\u0000b")).fieldErrors(),
        )
        assertEquals("K0val", olena.application().details.lastName)
    }

    @Test
    fun photosStayOnlyUntilTheAnswer() = kycWithDatabase { olena, postgres ->
        olena.save(details(documentNumber = "123450000")).expect(HttpStatusCode.NoContent)
        PhotoKinds.ALL.forEach { olena.photograph(it).expect(HttpStatusCode.NoContent) }
        olena.photograph(PhotoKinds.SELFIE, JPEG + 1).expect(HttpStatusCode.NoContent)
        assertEquals(PhotoKinds.ALL.toSet() to 3, olena.application().photos.toSet() to postgres.photos())

        olena.submit().expect(HttpStatusCode.NoContent)
        assertProblem(olena.photograph(PhotoKinds.SELFIE), HttpStatusCode.Conflict, KycApiErrorCodes.NOT_EDITABLE)
        val rejected = olena.answer()
        assertEquals(ApplicationStatuses.REJECTED to emptyList(), rejected.status to rejected.photos)
        assertEquals(0, postgres.photos())

        olena.fillIn(details())
        olena.submit().expect(HttpStatusCode.NoContent)
        val approved = olena.answer()
        assertEquals(ApplicationStatuses.APPROVED to emptyList(), approved.status to approved.photos)
        assertEquals(0, postgres.photos())
    }

    @Test
    fun anotherDocumentNeedsNewPhotosOfIt() = kyc { olena ->
        olena.save(details()).expect(HttpStatusCode.NoContent)
        PhotoKinds.ALL.forEach { olena.photograph(it).expect(HttpStatusCode.NoContent) }

        olena.save(details(firstName = "Olha")).expect(HttpStatusCode.NoContent)
        assertEquals(PhotoKinds.ALL.toSet(), olena.application().photos.toSet())

        olena.save(ApplicationDetails(documentType = DocumentTypes.PASSPORT)).expect(HttpStatusCode.NoContent)
        assertEquals(listOf(PhotoKinds.SELFIE), olena.application().photos)
        val missing = olena.submit().fieldErrors().keys.filter { it.startsWith("photos.") }
        assertEquals(listOf("photos.document_front"), missing)
    }

    @Test
    fun onlyAJpegOfAModestSizeIsAPhoto() = kyc { olena ->
        val largest = JPEG.copyOf(KycRules.MAX_PHOTO_BYTES)
        olena.photograph(PhotoKinds.SELFIE, largest).expect(HttpStatusCode.NoContent)
        assertProblem(
            olena.photograph(PhotoKinds.SELFIE, largest + 0),
            HttpStatusCode.PayloadTooLarge,
            KycApiErrorCodes.PHOTO_TOO_LARGE,
        )
        for (body in listOf("GIF89a".encodeToByteArray(), ByteArray(0))) {
            assertProblem(
                olena.photograph(PhotoKinds.SELFIE, body),
                HttpStatusCode.UnprocessableEntity,
                KycApiErrorCodes.PHOTO_UNREADABLE,
            )
        }
        assertProblem(
            olena.upload("$KYC/photos/selfie", JPEG, ContentType.Image.PNG),
            HttpStatusCode.UnsupportedMediaType,
            ApiErrorCodes.REQUEST_MALFORMED,
        )
        assertProblem(olena.photograph("cat"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertEquals(emptyList(), olena.signUp("Taras").application().photos)
    }

    @Test
    fun theBankOpensAccountsOnlyForPeopleItKnows() = kyc { olena ->
        assertProblem(olena.openAccount("UAH"), HttpStatusCode.Forbidden, AccountsApiErrorCodes.IDENTITY_REQUIRED)
        olena.fillIn(details())
        olena.submit().expect(HttpStatusCode.NoContent)
        assertProblem(olena.openAccount("UAH"), HttpStatusCode.Forbidden, AccountsApiErrorCodes.IDENTITY_REQUIRED)
        assertEquals(ApplicationStatuses.APPROVED, olena.answer().status)

        olena.openAccount("UAH").expect(HttpStatusCode.NoContent)
        assertProblem(olena.openAccount("EUR"), HttpStatusCode.Conflict, AccountsApiErrorCodes.CURRENCY_TAKEN)

        val bank = olena.bank()
        assertEquals(listOf("EUR", "UAH"), bank.accounts.map { it.currency })
    }

    @Test
    fun theAppHearsOfTheAnswerAndOthersSeeNothing() = kyc { olena ->
        val taras = olena.signUp("Taras")
        olena.fillIn(details())
        assertNull(taras.application().details.taxNumber)

        val socket = olena.connect()
        socket.nextText() // Listening.
        olena.submit().expect(HttpStatusCode.NoContent)
        assertEquals(KycSignal.CHANGED, socket.nextText())
        val signals = List(2) { socket.nextText() }
        assertTrue(KycSignal.CHANGED in signals, "The answer after the account: $signals")
        assertEquals(ApplicationStatuses.APPROVED, olena.application().status)
        socket.close()
    }

    @Test
    fun theBankHasEveryCurrencyOfTheApplication() {
        assertTrue(AccountsRules.CURRENCIES.containsAll(KycRules.CURRENCIES))
    }

    private fun kyc(test: suspend (olena: Person) -> Unit) = kycWithDatabase { olena, _ -> test(olena) }

    private fun kycWithDatabase(
        test: suspend (olena: Person, postgres: PostgreSQLContainer) -> Unit,
    ) = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                test(signUp(mailpit, "Olena"), postgres)
            }
        }
    }

    private suspend fun Person.application(): ApplicationResponse = call(HttpMethod.Get, KYC).read()

    private suspend fun Person.change(country: String? = null, phone: String? = null): HttpResponse =
        call(HttpMethod.Patch, "/v1/profile", UpdateProfileRequest(country = country, phone = phone))

    private suspend fun Person.save(details: ApplicationDetails) = call(HttpMethod.Put, "$KYC/draft", details)

    /** Everything an application needs to be sent. */
    private suspend fun Person.fillIn(details: ApplicationDetails) {
        save(details).expect(HttpStatusCode.NoContent)
        PhotoKinds.ALL.forEach { photograph(it).expect(HttpStatusCode.NoContent) }
    }

    private suspend fun Person.photograph(kind: String, jpeg: ByteArray = JPEG): HttpResponse =
        upload("$KYC/photos/$kind", jpeg, ContentType.Image.JPEG)

    /** How many are in the database, whoever they belong to. */
    private fun PostgreSQLContainer.photos(): Int =
        DriverManager.getConnection(jdbcUrl, username, password).use { connection ->
            connection.createStatement().executeQuery("SELECT count(*) FROM kyc_photo").use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }

    private suspend fun Person.submit() = call(HttpMethod.Post, "$KYC/submit")

    private suspend fun Person.openAccount(currency: String): HttpResponse =
        call(HttpMethod.Put, "/v1/accounts/${UUID.randomUUID()}", OpenAccountRequest("More", currency))

    private suspend fun Person.bank(): AccountChangesResponse =
        call(HttpMethod.Get, "/v1/accounts/changes?after=0").read()

    /** Waits for the end of the review. */
    private suspend fun Person.answer(): ApplicationResponse = withTimeout(15.seconds) {
        while (true) {
            application().takeIf { it.status != ApplicationStatuses.IN_REVIEW }?.let { return@withTimeout it }
            delay(200.milliseconds)
        }
        error("Unreachable")
    }

    private suspend fun HttpResponse.fieldErrors(): Map<String, String> {
        expect(HttpStatusCode.UnprocessableEntity)
        val problem = Json.decodeFromString<ProblemDetails>(bodyAsText())
        assertEquals(ApiErrorCodes.VALIDATION_FAILED, problem.code)
        return problem.fieldErrors.associate { it.field to it.code }
    }

    private fun details(firstName: String = "Olena", documentNumber: String = "123456789") = ApplicationDetails(
        firstName = firstName,
        lastName = "Koval",
        birthDate = "1990-12-31",
        taxNumber = "1234567890",
        documentType = DocumentTypes.ID_CARD,
        documentNumber = documentNumber,
        documentExpiresOn = LocalDate.now().plusYears(5).toString(),
        country = "UA",
        city = "Lviv",
        street = "Rynok 1",
        postalCode = "79000",
        currency = "EUR",
    )

    private companion object {
        const val KYC = "/v1/kyc/application"

        /** Its first bytes: the server doesn't look further. */
        val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    }
}
