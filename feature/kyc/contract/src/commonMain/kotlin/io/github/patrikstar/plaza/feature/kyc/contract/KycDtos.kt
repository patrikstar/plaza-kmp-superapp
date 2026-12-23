package io.github.patrikstar.plaza.feature.kyc.contract

import kotlinx.serialization.Serializable

/**
 * A plain class, like [ApplicationDetails]: personal data must not get into a log through `toString()`.
 *
 * @property status one of [ApplicationStatuses].
 * @property rejection why, when it was rejected: [REJECTION_DOCUMENT].
 * @property details without the tax and the document number after a rejection, and with only their last
 *   [VISIBLE_DIGITS] digits after an approval: the server forgets what it no longer needs.
 * @property photos which of [PhotoKinds] the server has. None after an answer.
 */
@Serializable
public class ApplicationResponse(
    public val status: String,
    public val rejection: String? = null,
    public val details: ApplicationDetails,
    public val photos: List<String> = emptyList(),
) {
    public companion object {
        /** The document couldn't be confirmed. */
        public const val REJECTION_DOCUMENT: String = "document"

        public const val VISIBLE_DIGITS: Int = 4
    }
}

/** Values of [ApplicationResponse.status]. */
public object ApplicationStatuses {
    public const val DRAFT: String = "draft"
    public const val IN_REVIEW: String = "in_review"
    public const val APPROVED: String = "approved"
    public const val REJECTED: String = "rejected"
}

/**
 * What a person says about themselves. In a draft anything can be missing.
 *
 * @property firstName in Latin letters, as in the document; so is [lastName].
 * @property birthDate ISO 8601, `1990-12-31`; so is [documentExpiresOn].
 * @property documentType one of [DocumentTypes].
 * @property documentNumber without spaces.
 * @property country of residence, ISO 3166-1 alpha-2. It comes from the profile (ADR-044): what a draft says is ignored.
 * @property currency of the first account, one of [KycRules.CURRENCIES].
 */
@Serializable
public class ApplicationDetails(
    public val firstName: String? = null,
    public val lastName: String? = null,
    public val birthDate: String? = null,
    public val taxNumber: String? = null,
    public val documentType: String? = null,
    public val documentNumber: String? = null,
    public val documentExpiresOn: String? = null,
    public val country: String? = null,
    public val city: String? = null,
    public val street: String? = null,
    public val postalCode: String? = null,
    public val currency: String? = null,
)

/** Values of [ApplicationDetails.documentType]. */
public object DocumentTypes {
    /** Nine digits. */
    public const val ID_CARD: String = "id_card"

    /** For travelling abroad: two letters and six digits. */
    public const val PASSPORT: String = "passport"
}

/** What is photographed; the values of [KycApi.Photo.kind]. */
public object PhotoKinds {
    /** The page with the photo, when the document is a passport. */
    public const val DOCUMENT_FRONT: String = "document_front"

    /** Only an ID card has one. */
    public const val DOCUMENT_BACK: String = "document_back"
    public const val SELFIE: String = "selfie"

    /** Of the document: they are deleted when the draft gets a document of another type. */
    public val OF_DOCUMENT: List<String> = listOf(DOCUMENT_FRONT, DOCUMENT_BACK)
    public val ALL: List<String> = OF_DOCUMENT + SELFIE

    /** Those an application with this [documentType] can't be sent without. */
    public fun neededFor(documentType: String?): List<String> =
        if (documentType == DocumentTypes.PASSPORT) ALL - DOCUMENT_BACK else ALL
}
