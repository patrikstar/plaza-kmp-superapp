package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.app.demo.DemoPicture.Box
import io.github.patrikstar.plaza.app.demo.DemoPicture.Circle
import io.github.patrikstar.plaza.app.demo.DemoPicture.Line
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.SellerResponse
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What is for sale when a demo starts; one of them is the user's. The people are made up. */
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
    )

    return listOf(
        listing(
            "bike",
            Marko,
            "City bike, 28 inch",
            "Seven gears, new tyres and a bell. Serviced this autumn.",
            6_500_00L to "UAH",
            ListingCategories.SPORT,
            "Lviv",
            3.hours,
        ),
        listing(
            "lamp", Sofia, "Desk lamp", "Warm light, three levels. Still in its box.",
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
        ),
        listing(
            "books",
            Danylo,
            "Five detective novels",
            "All read once. I'd like to sell them together.",
            380_00L to "UAH",
            ListingCategories.BOOKS,
            "Odesa",
            2.days,
        ),
        listing(
            "sofa",
            Sofia,
            "Two-seat sofa",
            "160 cm wide. The cover comes off and can be washed. Third floor, with a lift.",
            120_00L to "EUR",
            ListingCategories.HOME,
            "Kyiv",
            3.days,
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
            "blocks", Danylo, "Wooden blocks", "Forty pieces in four colors, for children from two years.",
            300_00L to "UAH", ListingCategories.KIDS, "Odesa", 6.days, ListingConditions.NEW,
        ),
    )
}

private val Marko = demoMarko.toSeller()
private val Sofia = demoSofia.toSeller()
private val Danylo = demoDanylo.toSeller()

private fun DemoPerson.toSeller() = SellerResponse(id, name)

private const val INK = 0x2B2D42
private const val STEEL = 0x8D99AE
private const val PAPER = 0xFFFFFF
private const val RED = 0xD1495B
private const val YELLOW = 0xEDAE49
private const val TEAL = 0x00798C
private const val GREEN = 0x66A182

/** By the photo's id. */
internal val demoPictures: Map<String, DemoPicture> = mapOf(
    "bike" to DemoPicture(
        0xDCEBE4,
        listOf(
            Circle(INK, 0.27, 0.64, radius = 0.18, inner = 0.155),
            Circle(INK, 0.73, 0.64, radius = 0.18, inner = 0.155),
            Line(TEAL, 0.27, 0.64, 0.40, 0.40, 0.03),
            Line(TEAL, 0.40, 0.40, 0.64, 0.40, 0.03),
            Line(TEAL, 0.27, 0.64, 0.48, 0.64, 0.03),
            Line(TEAL, 0.48, 0.64, 0.64, 0.40, 0.03),
            Line(TEAL, 0.48, 0.64, 0.38, 0.33, 0.03),
            Line(TEAL, 0.73, 0.64, 0.62, 0.30, 0.03),
            Line(INK, 0.32, 0.32, 0.44, 0.32, 0.035),
            Line(INK, 0.62, 0.30, 0.70, 0.28, 0.03),
            Circle(STEEL, 0.48, 0.64, radius = 0.04),
        ),
    ),
    "lamp" to DemoPicture(
        0xF6E7CB,
        listOf(
            Box(0xD9B98C, 0.0..1.0, 0.80..1.0),
            Line(INK, 0.38, 0.78, 0.62, 0.78, 0.05),
            Line(INK, 0.50, 0.78, 0.38, 0.50, 0.025),
            Line(INK, 0.38, 0.50, 0.58, 0.30, 0.025),
            Circle(0xFFF3C4, 0.64, 0.36, radius = 0.13),
            Line(RED, 0.53, 0.32, 0.67, 0.22, 0.12),
        ),
    ),
    "headphones" to DemoPicture(
        0xE3E1F1,
        listOf(
            Circle(INK, 0.50, 0.48, radius = 0.28, inner = 0.235),
            Box(0xE3E1F1, 0.15..0.85, 0.54..0.80),
            Line(INK, 0.245, 0.50, 0.245, 0.58, 0.045),
            Line(INK, 0.755, 0.50, 0.755, 0.58, 0.045),
            Line(RED, 0.27, 0.56, 0.27, 0.70, 0.12),
            Line(RED, 0.73, 0.56, 0.73, 0.70, 0.12),
        ),
    ),
    "books" to DemoPicture(
        0xEFE6DD,
        listOf(
            Box(0xB08968, 0.0..1.0, 0.78..0.84),
            Box(RED, 0.20..0.30, 0.34..0.78),
            Box(TEAL, 0.31..0.42, 0.28..0.78),
            Box(YELLOW, 0.43..0.52, 0.38..0.78),
            Box(INK, 0.53..0.65, 0.30..0.78),
            Box(GREEN, 0.66..0.77, 0.36..0.78),
            Box(PAPER, 0.33..0.40, 0.36..0.42),
            Box(PAPER, 0.55..0.63, 0.38..0.44),
        ),
    ),
    "sofa" to DemoPicture(
        0xE4EDF2,
        listOf(
            Box(0xC8B6A6, 0.0..1.0, 0.76..1.0),
            Line(INK, 0.24, 0.70, 0.24, 0.79, 0.025),
            Line(INK, 0.76, 0.70, 0.76, 0.79, 0.025),
            Line(TEAL, 0.28, 0.46, 0.72, 0.46, 0.18),
            Line(TEAL, 0.21, 0.56, 0.21, 0.68, 0.10),
            Line(TEAL, 0.79, 0.56, 0.79, 0.68, 0.10),
            Box(0x2F97A6, 0.27..0.495, 0.56..0.72),
            Box(0x2F97A6, 0.505..0.73, 0.56..0.72),
            Line(YELLOW, 0.35, 0.49, 0.41, 0.51, 0.11),
        ),
    ),
    "camera" to DemoPicture(
        0xF1DAD7,
        listOf(
            Line(INK, 0.24, 0.42, 0.76, 0.42, 0.10),
            Line(INK, 0.24, 0.66, 0.76, 0.66, 0.10),
            Box(INK, 0.19..0.81, 0.42..0.66),
            Box(STEEL, 0.19..0.81, 0.38..0.44),
            Box(STEEL, 0.42..0.58, 0.31..0.39),
            Circle(RED, 0.27, 0.36, radius = 0.03),
            Circle(STEEL, 0.50, 0.56, radius = 0.145),
            Circle(INK, 0.50, 0.56, radius = 0.12),
            Circle(TEAL, 0.50, 0.56, radius = 0.075),
            Circle(PAPER, 0.475, 0.535, radius = 0.02),
        ),
    ),
    "blocks" to DemoPicture(
        0xE8F0E0,
        listOf(
            Box(0xC9D8BC, 0.0..1.0, 0.76..1.0),
            Box(RED, 0.20..0.40, 0.58..0.78),
            Box(YELLOW, 0.42..0.62, 0.58..0.78),
            Box(TEAL, 0.64..0.84, 0.58..0.78),
            Box(GREEN, 0.31..0.51, 0.37..0.57),
            Box(RED, 0.53..0.73, 0.37..0.57),
            Circle(YELLOW, 0.52, 0.27, radius = 0.09),
        ),
    ),
)
