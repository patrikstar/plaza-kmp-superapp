package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.marketplace.contract.ListingCategories
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingConditions
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceRules
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

/** The marketplace on the real server and PostgreSQL (ADR-050). Needs Docker. */
class MarketplaceServerTest {

    @Test
    fun aListingIsPublishedChangedAndTakenDown() = bank { olena, taras ->
        olena.opened("Main", "UAH")
        val photos = List(3) { olena.uploadPhoto() }
        val id = UUID.randomUUID().toString()
        repeat(2) {
            olena.publish(listing(" Bike ", photos.take(2)), id).expect(HttpStatusCode.NoContent)
        }

        val seen = taras.listing(id).read<ListingResponse>()
        assertEquals(listOf("Bike", olena.id, "Olena Koval"), listOf(seen.title, seen.seller.id, seen.seller.name))
        assertEquals(photos.take(2), seen.photoIds)
        assertEquals(photos.first(), taras.search().listings.single().coverPhotoId)

        // Another order, one photo less and one more.
        val changed = listOf(photos[2], photos[0])
        olena.publish(listing("Red bike", changed), id).expect(HttpStatusCode.NoContent)
        val again = taras.listing(id).read<ListingResponse>()
        assertEquals("Red bike" to changed, again.title to again.photoIds)
        assertEquals(seen.publishedAt, again.publishedAt)
        taras.photo(photos[1]).expect(HttpStatusCode.NotFound)

        assertProblem(
            taras.publish(listing("Mine now", photos), id),
            HttpStatusCode.Conflict,
            MarketplaceApiErrorCodes.ACCOUNT_NEEDED,
        )
        taras.opened("Main", "UAH")
        assertProblem(
            taras.publish(listing("Mine now", photos), id),
            HttpStatusCode.Conflict,
            ApiErrorCodes.VERSION_CONFLICT,
        )
        assertProblem(taras.takeDown(id), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        repeat(2) { olena.takeDown(id).expect(HttpStatusCode.NoContent) }
        taras.listing(id).expect(HttpStatusCode.NotFound)
        taras.photo(photos[0]).expect(HttpStatusCode.NotFound)
        assertEquals(emptyList(), taras.search().listings)
        assertEquals(emptyList(), olena.mine())
    }

    @Test
    fun aPhotoIsKeptAsItCame() = bank { olena, taras ->
        olena.opened("Main", "UAH")
        val id = UUID.randomUUID().toString()
        olena.upload(id, PhotoSizes.FULL, jpeg(1)).expect(HttpStatusCode.NoContent)
        olena.upload(id, PhotoSizes.FULL, jpeg(2)).expect(HttpStatusCode.NoContent)

        val answer = olena.photo(id, PhotoSizes.FULL)
        assertContentEquals(jpeg(1), answer.bodyAsBytes())
        assertEquals("max-age=31536000, private, immutable", answer.headers[HttpHeaders.CacheControl])
        // Not published: nobody else has to know.
        taras.photo(id, PhotoSizes.FULL).expect(HttpStatusCode.NotFound)
        assertProblem(
            taras.upload(id, PhotoSizes.PREVIEW, jpeg(3)),
            HttpStatusCode.Conflict,
            ApiErrorCodes.VERSION_CONFLICT,
        )
        // One size is missing.
        assertEquals(
            mapOf("photoIds" to MarketplaceApiErrorCodes.PHOTO_MISSING),
            olena.publish(listing("Bike", listOf(id))).fieldErrors(),
        )

        val tooLarge = jpeg(1, size = 100 * 1024 + 1)
        assertProblem(
            olena.upload(UUID.randomUUID().toString(), PhotoSizes.PREVIEW, tooLarge),
            HttpStatusCode.PayloadTooLarge,
            MarketplaceApiErrorCodes.PHOTO_TOO_LARGE,
        )
        assertProblem(
            olena.upload(UUID.randomUUID().toString(), PhotoSizes.FULL, "not a picture".toByteArray()),
            HttpStatusCode.UnprocessableEntity,
            MarketplaceApiErrorCodes.PHOTO_UNREADABLE,
        )
        olena.upload(UUID.randomUUID().toString(), "huge", jpeg(1)).expect(HttpStatusCode.NotFound)
    }

    @Test
    fun aPhotoOfAnotherListingOrPersonIsRefused() = bank { olena, taras ->
        olena.opened("Main", "UAH")
        taras.opened("Main", "UAH")
        val photo = olena.uploadPhoto()
        val missing = mapOf("photoIds" to MarketplaceApiErrorCodes.PHOTO_MISSING)
        assertEquals(missing, taras.publish(listing("Not mine", listOf(photo))).fieldErrors())

        olena.publish(listing("Bike", listOf(photo))).expect(HttpStatusCode.NoContent)
        assertEquals(missing, olena.publish(listing("The same bike", listOf(photo))).fieldErrors())
        // Nothing of a refused listing is kept.
        assertEquals(listOf("Bike"), olena.search().listings.map { it.title })
    }

    @Test
    fun searchFindsPartsOfWordsInAnyLanguage() = bank { olena, _ ->
        olena.opened("Main", "UAH")
        olena.sell("Дитячий ВЕЛОСИПЕД", description = "Майже новий")
        olena.sell("Lamp 100%", description = "Bright")
        olena.sell("Lamp 1000", description = "Old_one")

        assertEquals(listOf("Дитячий ВЕЛОСИПЕД"), olena.titles("q=${"велосип нов".encodeURLParameter()}"))
        assertEquals(emptyList(), olena.titles("q=${"велосип lamp".encodeURLParameter()}"))
        // Not wildcards.
        assertEquals(listOf("Lamp 100%"), olena.titles("q=${"100%".encodeURLParameter()}"))
        assertEquals(listOf("Lamp 1000"), olena.titles("q=${"d_o".encodeURLParameter()}"))
        assertEquals(3, olena.titles("q=${"  ".encodeURLParameter()}").size)
    }

    @Test
    fun filtersAndSortingWorkTogether() = bank { olena, _ ->
        olena.opened("Main", "UAH")
        olena.opened("Euro", "EUR")
        olena.sell("Phone", price = 500_00, category = ListingCategories.ELECTRONICS)
        olena.sell(
            "Laptop",
            price = 900_00,
            category = ListingCategories.ELECTRONICS,
            condition = ListingConditions.NEW,
        )
        olena.sell("Tablet", price = 100_00, currency = "EUR", category = ListingCategories.ELECTRONICS)
        olena.sell("Chair", price = 200_00)

        assertEquals(listOf("Tablet", "Laptop", "Phone"), olena.titles("category=electronics"))
        assertEquals(listOf("Laptop"), olena.titles("condition=new"))
        assertEquals(listOf("Chair", "Phone", "Laptop"), olena.titles("currency=UAH&sort=cheapest"))
        assertEquals(listOf("Phone"), olena.titles("currency=UAH&minPrice=20001&maxPrice=50000"))
        assertEquals(
            mapOf("currency" to ValidationCodes.REQUIRED),
            olena.call(HttpMethod.Get, "$LISTINGS?sort=cheapest").fieldErrors(),
        )
    }

    @Test
    fun pagesDontShiftWhenSomethingNewArrives() = bank { olena, _ ->
        olena.opened("Main", "UAH")
        // The same price: only the id tells them apart.
        repeat(5) { olena.sell("Old $it", price = 100_00) }

        val first = olena.search("limit=2")
        olena.sell("New", price = 100_00)
        val second = olena.search("limit=2&after=${first.next}")
        val third = olena.search("limit=2&after=${second.next}")
        val titles = (first.listings + second.listings + third.listings).map { it.title }
        assertEquals(listOf("Old 4", "Old 3", "Old 2", "Old 1", "Old 0"), titles)
        assertNull(third.next)

        var page = olena.search("limit=4&currency=UAH&sort=cheapest")
        val cheapest = page.listings.toMutableList()
        while (page.next != null) {
            page = olena.search("limit=4&currency=UAH&sort=cheapest&after=${page.next}")
            cheapest += page.listings
        }
        assertEquals(6 to 6, cheapest.size to cheapest.distinctBy { it.id }.size)
    }

    @Test
    fun everyFieldIsChecked() = bank { olena, _ ->
        val wrong = ListingRequest(
            title = " ",
            description = "x".repeat(MarketplaceRules.MAX_DESCRIPTION_LENGTH + 1),
            priceMinor = 0,
            currency = "PLN",
            category = "weapons",
            condition = "broken",
            city = "Lviv\nKyiv",
            photoIds = emptyList(),
        )
        assertEquals(
            mapOf(
                "title" to ValidationCodes.REQUIRED,
                "description" to ValidationCodes.TOO_LONG,
                "city" to ValidationCodes.INVALID_FORMAT,
                "priceMinor" to ValidationCodes.INVALID_FORMAT,
                "currency" to ValidationCodes.INVALID_FORMAT,
                "category" to ValidationCodes.INVALID_FORMAT,
                "condition" to ValidationCodes.INVALID_FORMAT,
                "photoIds" to ValidationCodes.REQUIRED,
            ),
            olena.publish(wrong).fieldErrors(),
        )
        assertEquals(
            mapOf("after" to ValidationCodes.INVALID_FORMAT, "limit" to ValidationCodes.INVALID_FORMAT),
            olena.call(HttpMethod.Get, "$LISTINGS?after=yesterday&limit=51").fieldErrors(),
        )
    }
}

internal suspend fun Person.search(query: String = ""): ListingsResponse =
    call(HttpMethod.Get, "$LISTINGS?$query").read()

private suspend fun Person.titles(query: String): List<String> = search(query).listings.map { it.title }

internal suspend fun Person.mine() = call(HttpMethod.Get, "$LISTINGS/mine").read<MyListingsResponse>().listings

internal suspend fun Person.listing(id: String): HttpResponse = call(HttpMethod.Get, "$LISTINGS/$id")

internal suspend fun Person.takeDown(id: String): HttpResponse = call(HttpMethod.Delete, "$LISTINGS/$id")

internal suspend fun Person.publish(
    request: ListingRequest,
    id: String = UUID.randomUUID().toString(),
): HttpResponse = call(HttpMethod.Put, "$LISTINGS/$id", request)

private suspend fun Person.sell(
    title: String,
    price: Long = 100_00,
    currency: String = "UAH",
    description: String = "Works",
    category: String = ListingCategories.HOME,
    condition: String = ListingConditions.USED,
) {
    val request = listing(title, listOf(uploadPhoto()))
        .copy(
            priceMinor = price,
            currency = currency,
            description = description,
            category = category,
            condition = condition,
        )
    publish(request).expect(HttpStatusCode.NoContent)
}

/** The id of a photo in both sizes. */
internal suspend fun Person.uploadPhoto(): String = UUID.randomUUID().toString().also { id ->
    PhotoSizes.ALL.forEach { size -> upload(id, size, jpeg(1)).expect(HttpStatusCode.NoContent) }
}

private suspend fun Person.upload(id: String, size: String, jpeg: ByteArray): HttpResponse =
    upload("$PHOTOS/$id/$size", jpeg, ContentType.Image.JPEG)

internal suspend fun Person.photo(id: String, size: String = PhotoSizes.PREVIEW): HttpResponse =
    call(HttpMethod.Get, "$PHOTOS/$id/$size")

internal fun listing(title: String, photoIds: List<String>) = ListingRequest(
    title = title,
    description = "Works",
    priceMinor = 100_00,
    currency = "UAH",
    category = ListingCategories.HOME,
    condition = ListingConditions.USED,
    city = "Lviv",
    photoIds = photoIds,
)

/** Begins like a JPEG, which is all the server looks at. */
private fun jpeg(content: Byte, size: Int = 10): ByteArray =
    ByteArray(size) { content }.also { byteArrayOf(-1, -40, -1).copyInto(it) }

private suspend fun HttpResponse.fieldErrors(): Map<String, String> {
    val problem = Json.decodeFromString<ProblemDetails>(bodyAsText())
    assertEquals(ApiErrorCodes.VALIDATION_FAILED, problem.code)
    return problem.fieldErrors.associate { it.field to it.code }
}

private const val LISTINGS = "/v1/marketplace/listings"
private const val PHOTOS = "/v1/marketplace/photos"
