package io.github.patrikstar.plaza.feature.kyc.data

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationResponse
import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.DocumentTypes
import io.github.patrikstar.plaza.feature.kyc.contract.PhotoKinds
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationRules
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.datetime.LocalDate

internal fun ApplicationResponse.toDomain() = IdentityApplication(
    status = when (status) {
        ApplicationStatuses.DRAFT -> ApplicationStatus.Draft
        ApplicationStatuses.IN_REVIEW -> ApplicationStatus.InReview
        ApplicationStatuses.APPROVED -> ApplicationStatus.Approved
        ApplicationStatuses.REJECTED -> ApplicationStatus.Rejected
        else -> error("Unknown status of an application: $status")
    },
    details = details.toDomain(),
    photos = PHOTO_KINDS.filterValues { it in photos }.keys,
)

internal fun PhotoKind.toDto(): String = PHOTO_KINDS.getValue(this)

/** A draft may hold anything: what this app can't show counts as not filled in. */
private fun ApplicationDetails.toDomain() = PersonDetails(
    firstName = firstName.orEmpty(),
    lastName = lastName.orEmpty(),
    birthDate = birthDate?.let(LocalDate.Formats.ISO::parseOrNull),
    taxNumber = taxNumber.orEmpty(),
    documentType = DOCUMENT_TYPES.entries.firstOrNull { it.value == documentType }?.key,
    documentNumber = documentNumber.orEmpty(),
    documentExpiresOn = documentExpiresOn?.let(LocalDate.Formats.ISO::parseOrNull),
    country = country?.let(Country::of),
    city = city.orEmpty(),
    street = street.orEmpty(),
    postalCode = postalCode.orEmpty(),
    currency = ApplicationRules.CURRENCIES.firstOrNull { it.code == currency },
)

internal fun PersonDetails.toDto() = ApplicationDetails(
    firstName = firstName.ifEmpty { null },
    lastName = lastName.ifEmpty { null },
    birthDate = birthDate?.toString(),
    taxNumber = taxNumber.ifEmpty { null },
    documentType = documentType?.let(DOCUMENT_TYPES::getValue),
    documentNumber = documentNumber.ifEmpty { null },
    documentExpiresOn = documentExpiresOn?.toString(),
    // The server takes it from the profile.
    country = null,
    city = city.ifEmpty { null },
    street = street.ifEmpty { null },
    postalCode = postalCode.ifEmpty { null },
    currency = currency?.code,
)

private val PHOTO_KINDS = mapOf(
    PhotoKind.DocumentFront to PhotoKinds.DOCUMENT_FRONT,
    PhotoKind.DocumentBack to PhotoKinds.DOCUMENT_BACK,
    PhotoKind.Selfie to PhotoKinds.SELFIE,
)

private val DOCUMENT_TYPES = mapOf(
    DocumentType.IdCard to DocumentTypes.ID_CARD,
    DocumentType.Passport to DocumentTypes.PASSPORT,
)
