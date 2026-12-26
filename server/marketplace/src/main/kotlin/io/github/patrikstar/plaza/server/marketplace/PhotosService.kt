package io.github.patrikstar.plaza.server.marketplace

import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.isJpeg
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.refused
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.days

/** The pictures of listings (ADR-050). They are kept as they come: nothing here decodes them. */
internal class PhotosService(private val store: MarketplaceStore, private val clock: Clock) {

    /** How much of a request's body is worth reading. */
    fun maxBytes(size: String): Int = PhotoSizes.maxBytes(size) ?: throw notFound("This size of a photo")

    suspend fun save(userId: UUID, photoId: String, size: String, jpeg: ByteArray) {
        val id = uuid(photoId)
        if (jpeg.size > maxBytes(size)) throw tooLarge(size)
        if (!jpeg.isJpeg) throw refused(MarketplaceApiErrorCodes.PHOTO_UNREADABLE, "The photo isn't a JPEG")
        store.transaction {
            addPhoto(id, userId, clock.millis())
            // Locked: it may be old enough to be deleted at this moment.
            val photo = lockPhotos(listOf(id)).singleOrNull()
            if (photo?.ownerId != userId) throw conflict(ApiErrorCodes.VERSION_CONFLICT, "Another photo has this id")
            addPhotoFile(id, size, jpeg)
        }
    }

    suspend fun photo(userId: UUID, photoId: String, size: String): ByteArray {
        val id = uuid(photoId)
        maxBytes(size)
        return store.transaction { photoFile(id, size, userId) } ?: throw notFound("This photo")
    }

    suspend fun deleteUnused() {
        store.transaction { deleteUnusedPhotos(clock.millis() - UNUSED_LIFETIME.inWholeMilliseconds) }
    }

    private companion object {
        val UNUSED_LIFETIME = 1.days
    }
}

private fun tooLarge(size: String) = ApiException(
    HttpStatusCode.PayloadTooLarge,
    MarketplaceApiErrorCodes.PHOTO_TOO_LARGE,
    "A photo in the size '$size' has more than ${PhotoSizes.maxBytes(size)} bytes",
)
