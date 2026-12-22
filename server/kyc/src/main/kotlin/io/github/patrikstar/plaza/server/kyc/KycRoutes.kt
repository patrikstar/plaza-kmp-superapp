package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.KycApi
import io.github.patrikstar.plaza.feature.kyc.contract.KycRules
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.UnsupportedMediaTypeException
import io.ktor.server.request.contentType
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.resources.get
import io.ktor.server.resources.post
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray

internal fun Route.kycRoutes(kyc: KycService) {
    authenticate(ACCESS_TOKEN) {
        get<KycApi> { call.respond(kyc.application(call.signedInUser().id)) }
        put<KycApi.Draft> {
            kyc.saveDraft(call.signedInUser().id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<KycApi.Photo> { route ->
            if (!call.request.contentType().match(ContentType.Image.JPEG)) {
                throw UnsupportedMediaTypeException(call.request.contentType())
            }
            // One byte more than allowed is enough to know: an endless body isn't read to its end.
            val photo = call.receiveChannel().readBuffer(KycRules.MAX_PHOTO_BYTES + 1L).readByteArray()
            kyc.savePhoto(call.signedInUser().id, route.kind, photo)
            call.respond(HttpStatusCode.NoContent)
        }
        post<KycApi.Submit> {
            kyc.submit(call.signedInUser().id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
