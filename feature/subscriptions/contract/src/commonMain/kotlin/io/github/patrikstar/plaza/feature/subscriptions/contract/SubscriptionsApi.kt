package io.github.patrikstar.plaza.feature.subscriptions.contract

import io.ktor.resources.Resource

/** What a user pays for again and again (ADR-052); every route needs an access token. `GET` → [SubscriptionsResponse]. */
@Resource("/v1/subscriptions")
public class SubscriptionsApi {

    /** `GET` → [ServicesResponse]: the catalogue to choose from. */
    @Resource("services")
    public class Services(public val parent: SubscriptionsApi = SubscriptionsApi())

    /**
     * - `PUT` [SubscriptionRequest] → 204: adds a subscription, or changes mine. The app makes the [id], a UUID, so it can be
     *   repeated.
     *   With a card that can't pay for it: [SubscriptionsApiErrorCodes.CARD_UNUSABLE].
     * - `DELETE` → 204: removes mine. It can be repeated.
     */
    @Resource("{id}")
    public class Subscription(public val id: String, public val parent: SubscriptionsApi = SubscriptionsApi())
}

/** Text frames the server sends through the live connection (ADR-035) that belong to subscriptions. */
public object SubscriptionsSignal {
    /** One of mine is new, has changed or is gone: ask for [SubscriptionsApi]. */
    public const val CHANGED: String = """{"type":"subscriptions_changed"}"""
}

/** Values of `code` that only subscriptions answer with. */
public object SubscriptionsApiErrorCodes {
    /** The card isn't mine, its account is closed, or it is in another currency. */
    public const val CARD_UNUSABLE: String = "subscriptions.card_unusable"
}

/** What the server accepts. */
public object SubscriptionsRules {
    public const val MAX_NAME_LENGTH: Int = 60

    /** A million in the major unit. */
    public const val MAX_AMOUNT_MINOR: Long = 100_000_000

    /** Years a first payment can be in. */
    public val FIRST_YEARS: IntRange = 2000..2100

    /** ISO 4217 codes; the bank must have accounts in them. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")
}
