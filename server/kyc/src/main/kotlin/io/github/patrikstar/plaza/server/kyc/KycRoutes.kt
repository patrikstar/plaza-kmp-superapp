package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.KycApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.resources.get
import io.ktor.server.resources.post
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route

internal fun Route.kycRoutes(kyc: KycService) {
    authenticate(ACCESS_TOKEN) {
        get<KycApi> { call.respond(kyc.application(call.signedInUser().id)) }
        put<KycApi.Draft> {
            kyc.saveDraft(call.signedInUser().id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        post<KycApi.Submit> {
            kyc.submit(call.signedInUser().id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
