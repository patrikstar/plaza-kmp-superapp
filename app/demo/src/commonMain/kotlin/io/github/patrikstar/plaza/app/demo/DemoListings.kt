package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.SellerResponse
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What is for sale when a demo starts; two are the user's, and two are in [demoOrders]. The people are made up. */
internal fun demoListings(now: Instant): List<ListingResponse> {
    fun listing(
        photo: String,
        seller: SellerResponse,
        title: String,
        description: String,
        price: Pair<Long, String>,
        category: String,
        city: String,
        age: Duration,
        condition: String = ListingConditions.USED,
        status: String = ListingStatuses.ACTIVE,
    ) = ListingResponse(
        id = "demo-$photo",
        seller = seller,
        title = title,
        description = description,
        priceMinor = price.first,
        currency = price.second,
        category = category,
        condition = condition,
        city = city,
        photoIds = listOf(photo),
        publishedAt = (now - age).toEpochMilliseconds(),
        status = status,
    )

    return listOf(
        listing(
            "bike",
            Marko,
            "City bike, 28 inch",
            "Steel frame and new tyres. Serviced this autumn.",
            6_500_00L to "UAH",
            ListingCategories.SPORT,
            "Lviv",
            3.hours,
        ),
        listing(
            "lamp", Sofia, "Desk lamp", "Warm light, three levels. I bought two and need one.",
            450_00L to "UAH", ListingCategories.HOME, "Kyiv", 9.hours, ListingConditions.NEW,
        ),
        listing(
            "headphones",
            Marko,
            "Wireless headphones",
            "Noise cancelling, about 25 hours on a charge. With a case.",
            70_00L to "EUR",
            ListingCategories.ELECTRONICS,
            "Lviv",
            1.days,
            status = ListingStatuses.RESERVED,
        ),
        listing(
            "books",
            Danylo,
            "Old books",
            "From my grandmother's shelf. I'd like to sell them together.",
            380_00L to "UAH",
            ListingCategories.BOOKS,
            "Odesa",
            2.days,
        ),
        listing(
            "sofa",
            DemoUser,
            "Two-seat sofa",
            "160 cm wide. The cover comes off and can be washed. Third floor, with a lift.",
            120_00L to "EUR",
            ListingCategories.HOME,
            "Lviv",
            3.days,
            status = ListingStatuses.RESERVED,
        ),
        listing(
            "camera",
            DemoUser,
            "Film camera",
            "Works, the light meter too. I'll add a roll of film.",
            2_900_00L to "UAH",
            ListingCategories.ELECTRONICS,
            "Lviv",
            4.days,
        ),
        listing(
            "blocks", Danylo, "Wooden blocks", "Forty pieces in bright colors, for children from two years.",
            300_00L to "UAH", ListingCategories.KIDS, "Odesa", 6.days, ListingConditions.NEW,
        ),
    )
}

private val Marko = demoMarko.toSeller()
private val Sofia = demoSofia.toSeller()
private val Danylo = demoDanylo.toSeller()

private fun DemoPerson.toSeller() = SellerResponse(id, name)
