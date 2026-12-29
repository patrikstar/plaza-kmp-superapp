package io.github.patrikstar.plaza.feature.kyc.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.KycRepository
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 22)

internal val COMPLETE = PersonDetails(
    firstName = "Olena",
    lastName = "Koval",
    birthDate = LocalDate(1990, 12, 31),
    taxNumber = "1234567890",
    documentType = DocumentType.IdCard,
    documentNumber = "123456789",
    documentExpiresOn = LocalDate(2030, 1, 2),
    country = Country.UA,
    city = "Lviv",
    street = "Rynok 1",
    postalCode = "79000",
    currency = Currency.EUR,
)

internal class FakeKycRepository : KycRepository {
    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    val application = MutableStateFlow(IdentityApplication(ApplicationStatus.Draft, PersonDetails()))
    val saved = mutableListOf<PersonDetails>()

    /** The next write fails with it. */
    var failure: AppError? = null

    override fun observeApplication(): Flow<IdentityApplication> = application

    override suspend fun saveDraft(details: PersonDetails): Outcome<Unit> = answer {
        saved += details
        application.update { current ->
            val isSameDocument = current.details.documentType == details.documentType
            val photos = if (isSameDocument) current.photos else current.photos intersect setOf(PhotoKind.Selfie)
            IdentityApplication(ApplicationStatus.Draft, details, photos)
        }
    }

    override suspend fun savePhoto(kind: PhotoKind, jpeg: ByteArray): Outcome<Unit> = answer {
        application.update { it.copy(photos = it.photos + kind) }
    }

    override suspend fun submit(): Outcome<Unit> = answer {
        application.update { it.copy(status = ApplicationStatus.InReview) }
    }

    private fun answer(block: () -> Unit): Outcome<Unit> {
        failure?.let {
            failure = null
            return Outcome.Failure(it)
        }
        block()
        return Outcome.Success(Unit)
    }
}
