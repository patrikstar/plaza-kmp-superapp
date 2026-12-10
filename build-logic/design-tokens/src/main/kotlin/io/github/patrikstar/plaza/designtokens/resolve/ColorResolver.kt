package io.github.patrikstar.plaza.designtokens.resolve

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.json.JsonValue
import io.github.patrikstar.plaza.designtokens.model.RawToken
import io.github.patrikstar.plaza.designtokens.model.TokenPath

/**
 * Resolves color tokens, following aliases like `{palette.indigo.500}` to their final value.
 *
 * Collects ALL problems (unknown references, cycles, wrong types, invalid colors) instead of failing on the first,
 * so one build run shows everything that needs fixing.
 */
class ColorResolver(tokens: List<RawToken>) {

    private val byPath: Map<String, RawToken> = tokens.associateBy { it.path.toString() }
    private val cache = HashMap<String, SrgbColor>()

    val errors = mutableListOf<String>()

    /** Resolves every color token whose path starts with [prefix] (e.g. `color`). */
    fun resolveAll(prefix: String): Map<TokenPath, SrgbColor> =
        byPath.values
            .filter { it.path.segments.firstOrNull() == prefix }
            .mapNotNull { token -> resolve(token.path.toString(), chain = emptyList())?.let { token.path to it } }
            .toMap()

    private fun resolve(path: String, chain: List<String>): SrgbColor? {
        cache[path]?.let { return it }
        if (path in chain) {
            errors += "Alias cycle: ${(chain + path).joinToString(" -> ")}"
            return null
        }
        val token = byPath[path]
        if (token == null) {
            errors += "Unknown token '{$path}' referenced from '${chain.lastOrNull()}'"
            return null
        }
        if (token.type != "color") {
            errors += "${token.source}: '$path' has type '${token.type}', expected 'color'"
            return null
        }
        val value = token.value
        val alias = (value as? JsonValue.Str)?.value?.let { ALIAS.matchEntire(it)?.groupValues?.get(1) }
        val result = when {
            alias != null -> resolve(alias, chain + path)
            else -> try {
                SrgbColor.fromDtcg(value, "${token.source}: '$path'")
            } catch (e: IllegalArgumentException) {
                errors += e.message ?: "Invalid color at '$path'"
                null
            }
        }
        if (result != null) cache[path] = result
        return result
    }

    private companion object {
        val ALIAS = Regex("""^\{([^{}]+)}$""")
    }
}
