package io.github.patrikstar.plaza.designtokens.model

import io.github.patrikstar.plaza.designtokens.json.JsonValue

/** Dot-separated token path, e.g. `color.text.primary`. */
data class TokenPath(val segments: List<String>) {
    override fun toString(): String = segments.joinToString(".")

    companion object {
        fun parse(value: String): TokenPath = TokenPath(value.split('.'))
    }
}

/** A token as written in the file: its `$value` is not resolved yet (may be an alias). */
data class RawToken(
    val path: TokenPath,
    val type: String?,
    val value: JsonValue,
    val description: String?,
    val source: String,
    /** DTCG `$extensions` of the token: vendor-specific metadata (e.g. iOS text style). */
    val extensions: JsonValue.Obj? = null,
)

/**
 * Flattens a DTCG token tree.
 *
 * DTCG rules implemented here:
 * - a node with `$value` is a token, any other object is a group;
 * - `$type` is inherited from the closest group that declares it;
 * - keys starting with `$` are reserved (metadata), never tokens or groups.
 */
object TokenTree {
    fun flatten(root: JsonValue, source: String): List<RawToken> {
        val result = ArrayList<RawToken>()
        visit(root, emptyList(), inheritedType = null, source = source, out = result)
        return result
    }

    private fun visit(
        node: JsonValue,
        path: List<String>,
        inheritedType: String?,
        source: String,
        out: MutableList<RawToken>,
    ) {
        if (node !is JsonValue.Obj) {
            throw DesignTokenException("$source: '${path.joinToString(".")}' must be an object")
        }
        val type = (node.members["\$type"] as? JsonValue.Str)?.value ?: inheritedType
        val value = node.members["\$value"]
        if (value != null) {
            out += RawToken(
                path = TokenPath(path),
                type = type,
                value = value,
                description = (node.members["\$description"] as? JsonValue.Str)?.value,
                source = source,
                extensions = node.members["\$extensions"] as? JsonValue.Obj,
            )
            return
        }
        for ((key, child) in node.members) {
            if (key.startsWith("$")) continue
            if (key.contains('.') || key.contains('{') || key.contains('}')) {
                throw DesignTokenException("$source: invalid token/group name '$key' (must not contain '.', '{', '}')")
            }
            visit(child, path + key, type, source, out)
        }
    }
}

/** Every validation problem in the token set; the build fails with all of them listed at once. */
class DesignTokenException(message: String) : RuntimeException(message)
