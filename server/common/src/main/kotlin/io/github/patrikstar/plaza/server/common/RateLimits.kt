package io.github.patrikstar.plaza.server.common

import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import kotlin.time.Duration.Companion.minutes

/** At most [requests] in ten minutes from one signed-in person, over all the routes inside `rateLimit(name)`. */
fun RateLimitConfig.limitPerPerson(name: RateLimitName, requests: Int) {
    register(name) {
        rateLimiter(limit = requests, refillPeriod = 10.minutes)
        requestKey { call -> call.signedInUser().id }
    }
}
