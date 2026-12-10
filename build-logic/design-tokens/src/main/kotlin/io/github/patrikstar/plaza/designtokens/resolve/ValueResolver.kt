package io.github.patrikstar.plaza.designtokens.resolve

import io.github.patrikstar.plaza.designtokens.json.JsonValue
import io.github.patrikstar.plaza.designtokens.model.RawToken

/**
 * Resolves aliases (`{group.token}`) for any token type and inside composite values,
 * e.g. `"fontFamily": "{font.family.base}"` within a typography token.
 * Problems are collected in [errors]; unresolved values are returned as `null`.
 */
class ValueResolver(tokens: List<RawToken>) {

    private val byPath: Map<String, RawToken> = tokens.associateBy { it.path.toString() }

    val errors = mutableListOf<String>()

    /** Follows an alias chain to the token that holds a literal value. */
    fun resolveToken(path: String, from: String, chain: List<String> = emptyList()): RawToken? {
        if (path in chain) {
            errors += "Alias cycle: ${(chain + path).joinToString(" -> ")}"
            return null
        }
        val token = byPath[path] ?: run {
            errors += "Unknown token '{$path}' referenced from '$from'"
            return null
        }
        val alias = aliasOf(token.value) ?: return token
        return resolveToken(alias, from = path, chain = chain + path)
    }

    /** Returns [value] with a top-level alias replaced by the referenced token's value. */
    fun resolveValue(value: JsonValue, from: String): JsonValue? {
        val alias = aliasOf(value) ?: return value
        return resolveToken(alias, from)?.value
    }

    companion object {
        private val ALIAS = Regex("""^\{([^{}]+)}$""")

        fun aliasOf(value: JsonValue): String? =
            (value as? JsonValue.Str)?.value?.let { ALIAS.matchEntire(it)?.groupValues?.get(1) }
    }
}
