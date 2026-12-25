package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode

/** The identity check is passed, so only the phone number can be changed (ADR-044). */
internal class DemoProfile {
    private var phone = "+380501234567"

    fun answer(request: DemoRequest): DemoAnswer = when {
        request.path.size != 2 -> DemoAnswer.notFound
        request.method == HttpMethod.Get -> profile()
        request.method == HttpMethod.Patch -> change(request.read(UpdateProfileRequest.serializer()))
        else -> DemoAnswer.notFound
    }

    private fun change(request: UpdateProfileRequest): DemoAnswer {
        val new = request.phone ?: phone
        val isLocked =
            listOfNotNull(request.firstName, request.lastName, request.birthDate, request.country).isNotEmpty()
        if (isLocked || PhoneNumber.parse(new)?.value != new) {
            return DemoAnswer.problem(HttpStatusCode.UnprocessableEntity, ApiErrorCodes.VALIDATION_FAILED)
        }
        phone = new
        return profile()
    }

    private fun profile() = DemoAnswer.ok(
        ProfileResponse.serializer(),
        ProfileResponse(
            id = "demo",
            name = "Olena Koval",
            email = "olena@plaza.example",
            country = "UA",
            firstName = "Olena",
            lastName = "Koval",
            birthDate = "1994-05-17",
            phone = phone,
            editable = listOf(ProfileFields.PHONE),
        ),
    )
}
