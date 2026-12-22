package io.github.patrikstar.plaza.server.common

import java.util.UUID

/** `null` when it isn't one: ids come from requests. */
fun parseUuid(value: String): UUID? = try {
    UUID.fromString(value)
} catch (_: IllegalArgumentException) {
    null
}
