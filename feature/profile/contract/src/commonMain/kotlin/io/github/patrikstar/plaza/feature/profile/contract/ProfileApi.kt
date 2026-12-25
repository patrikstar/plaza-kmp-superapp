package io.github.patrikstar.plaza.feature.profile.contract

import io.ktor.resources.Resource

/**
 * The signed-in person's profile; needs an access token. `GET` → [ProfileResponse].
 *
 * `PATCH` [UpdateProfileRequest] → [ProfileResponse]: changes the fields it names (ADR-044). All or none: a wrong field,
 * or one that isn't in [ProfileResponse.editable], is a field error.
 */
@Resource("/v1/profile")
public class ProfileApi {
    /** `POST` [DeleteProfileRequest] → 204. A `POST`, because a `DELETE` can't be relied on to carry a body. */
    @Resource("delete")
    public class Delete(public val parent: ProfileApi = ProfileApi())
}
