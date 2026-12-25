package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPhoto
import io.ktor.resources.href
import io.ktor.resources.serialization.ResourcesFormat

/** Where the photos are; loading one needs the user's access token, as everything on our server. */
internal class PhotoUrls(private val address: ServerAddress) {
    private val format = ResourcesFormat()

    fun photo(id: String) = ListingPhoto(id, fullUrl = url(id, PhotoSizes.FULL), previewUrl = preview(id))

    fun preview(id: String): String = url(id, PhotoSizes.PREVIEW)

    private fun url(id: String, size: String) =
        address.url.trimEnd('/') + href(format, MarketplaceApi.Photo(id, size))
}
