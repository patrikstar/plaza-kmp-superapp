package io.github.patrikstar.plaza.feature.kyc.domain

import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.datetime.LocalDate

/** What I told the bank about myself, and what it answered (ADR-037). A person has one. */
public data class IdentityApplication(
    val status: ApplicationStatus,
    val details: PersonDetails,
    /** Those the bank has. It deletes them when it answers, and shows them to nobody, not even to me. */
    val photos: Set<PhotoKind> = emptySet(),
)

public enum class ApplicationStatus {
    Draft,
    InReview,

    /** [PersonDetails.taxNumber] and [PersonDetails.documentNumber] are only their last digits now. */
    Approved,

    /** The document couldn't be confirmed. Both numbers are erased; the rest can be corrected and sent again. */
    Rejected,
}

/** In a draft anything can be missing: an empty text or `null`. */
public data class PersonDetails(
    /** In Latin letters, as in the document; so is [lastName]. */
    val firstName: String = "",
    val lastName: String = "",
    val birthDate: LocalDate? = null,
    val taxNumber: String = "",
    val documentType: DocumentType? = null,
    /** Without spaces. */
    val documentNumber: String = "",
    val documentExpiresOn: LocalDate? = null,
    /** Of residence, from the profile (ADR-044). `null` when this app doesn't know it. */
    val country: Country? = null,
    val city: String = "",
    val street: String = "",
    val postalCode: String = "",
    /** Of the first account. */
    val currency: Currency? = null,
) {
    /** Nothing yet beyond what the server took over from the sign-up: the person hasn't begun. */
    public val isUntouched: Boolean
        get() = copy(firstName = "", lastName = "", birthDate = null, country = null) == PersonDetails()

    /** Personal data must not get into a log. */
    override fun toString(): String = "PersonDetails"
}

public enum class DocumentType {
    /** Nine digits. */
    IdCard,

    /** Two letters and six digits. */
    Passport,
}

public enum class PhotoKind {
    /** The page with the photo, when the document is a passport. */
    DocumentFront,
    DocumentBack,
    Selfie,
}
