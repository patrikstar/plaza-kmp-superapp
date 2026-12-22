package io.github.patrikstar.plaza.feature.kyc.contract

import io.ktor.resources.Resource

/**
 * My identity check (ADR-037); every route needs an access token. A person has one application: a rejected one is
 * corrected and sent again.
 *
 * `GET` → [ApplicationResponse]; an empty draft for someone who hasn't begun.
 */
@Resource("/v1/kyc/application")
public class KycApi {

    /**
     * `PUT` [ApplicationDetails] → 204: replaces the draft. Whatever isn't filled in yet is `null`. A rejected
     * application becomes a draft again; one that is sent or approved is [KycApiErrorCodes.NOT_EDITABLE].
     */
    @Resource("draft")
    public class Draft(public val parent: KycApi = KycApi())

    /**
     * `PUT` a JPEG (`image/jpeg`, up to [KycRules.MAX_PHOTO_BYTES]) → 204: adds or replaces the photo of this [kind], one
     * of [PhotoKinds]. Editable when the draft is. No route gives a photo back.
     */
    @Resource("photos/{kind}")
    public class Photo(public val kind: String, public val parent: KycApi = KycApi())

    /**
     * `POST` → 204: sends the draft, which must be complete, and agrees to the check. The answer comes later;
     * [KycSignal] tells when. Sending again changes nothing. A missing photo is an error of the field `photos.<kind>`.
     */
    @Resource("submit")
    public class Submit(public val parent: KycApi = KycApi())
}

/** Error codes of [KycApi] (the ADR-009 catalog). */
public object KycApiErrorCodes {
    /** 409: it is being checked, or was approved. */
    public const val NOT_EDITABLE: String = "kyc.application.not_editable"

    /** 413: larger than [KycRules.MAX_PHOTO_BYTES]. */
    public const val PHOTO_TOO_LARGE: String = "kyc.photo.too_large"

    /** 422: not a JPEG. */
    public const val PHOTO_UNREADABLE: String = "kyc.photo.unreadable"

    /** For the field `birthDate`: younger than [KycRules.MIN_AGE_YEARS]. */
    public const val TOO_YOUNG: String = "kyc.application.too_young"

    /** For the field `documentExpiresOn`: no longer valid today. */
    public const val DOCUMENT_EXPIRED: String = "kyc.application.document_expired"
}

/** What the server accepts. */
public object KycRules {
    public const val MIN_AGE_YEARS: Int = 18
    public const val MAX_TEXT_LENGTH: Int = 70
    public const val MAX_POSTAL_CODE_LENGTH: Int = 12
    public const val TAX_NUMBER_LENGTH: Int = 10
    public const val MAX_PHOTO_BYTES: Int = 2 * 1024 * 1024

    /** ISO 4217 codes the first account can be opened in; the bank must have them. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")
}

/** Text frames the server sends through the live connection (ADR-035) that belong to the identity check. */
public object KycSignal {
    /** My application changed, maybe on another device: ask for it. */
    public const val CHANGED: String = """{"type":"kyc_changed"}"""
}
