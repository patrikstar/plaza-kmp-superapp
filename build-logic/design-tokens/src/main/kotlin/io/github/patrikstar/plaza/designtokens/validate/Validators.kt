package io.github.patrikstar.plaza.designtokens.validate

import io.github.patrikstar.plaza.designtokens.color.SrgbColor
import io.github.patrikstar.plaza.designtokens.json.JsonValue
import io.github.patrikstar.plaza.designtokens.model.TokenPath

/** Every theme must define exactly the same semantic tokens — a token missing in one theme is a bug. */
object ThemeParity {
    fun check(themes: Map<String, Map<TokenPath, SrgbColor>>): List<String> {
        val all = themes.values.flatMap { it.keys }.toSet()
        return themes.flatMap { (theme, colors) ->
            (all - colors.keys).map { "Theme '$theme' is missing token '$it'" }
        }
    }
}

data class ContrastRule(val foreground: TokenPath, val background: TokenPath, val minRatio: Double)

data class ContrastResult(val theme: String, val rule: ContrastRule, val ratio: Double) {
    val passes: Boolean get() = ratio + 1e-9 >= rule.minRatio
}

/** WCAG contrast lint: checks declared foreground/background pairs in every theme. */
object ContrastCheck {

    const val EXTENSION_KEY = "io.github.patrikstar.plaza.contrast"

    fun parseRules(root: JsonValue, source: String): List<ContrastRule> {
        val extensions = (root as? JsonValue.Obj)?.members?.get("\$extensions") as? JsonValue.Obj
        val list = extensions?.members?.get(EXTENSION_KEY) as? JsonValue.Arr
            ?: throw IllegalArgumentException("$source: missing \$extensions.\"$EXTENSION_KEY\" array")
        return list.items.mapIndexed { index, item ->
            val obj = item as? JsonValue.Obj ?: throw IllegalArgumentException("$source: rule #$index must be an object")
            fun str(key: String) = (obj.members[key] as? JsonValue.Str)?.value
                ?: throw IllegalArgumentException("$source: rule #$index has no '$key'")
            val ratio = (obj.members["minRatio"] as? JsonValue.Num)?.value
                ?: throw IllegalArgumentException("$source: rule #$index has no 'minRatio'")
            ContrastRule(TokenPath.parse(str("foreground")), TokenPath.parse(str("background")), ratio)
        }
    }

    /** Returns one result per (theme, rule); unknown tokens are reported in [errors]. */
    fun evaluate(
        themes: Map<String, Map<TokenPath, SrgbColor>>,
        rules: List<ContrastRule>,
        errors: MutableList<String>,
    ): List<ContrastResult> = themes.flatMap { (theme, colors) ->
        rules.mapNotNull { rule ->
            val fg = colors[rule.foreground]
            val bg = colors[rule.background]
            if (fg == null || bg == null) {
                errors += "Contrast rule refers to unknown token in theme '$theme': ${rule.foreground} on ${rule.background}"
                null
            } else {
                ContrastResult(theme, rule, fg.contrastWith(bg))
            }
        }
    }
}
