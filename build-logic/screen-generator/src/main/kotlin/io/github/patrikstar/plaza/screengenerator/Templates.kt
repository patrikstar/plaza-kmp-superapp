package io.github.patrikstar.plaza.screengenerator

/** `{{key}}` placeholders, filled from a map. Unknown or missing keys fail: a half-rendered file is worse than none. */
object Templates {
    private val PLACEHOLDER = Regex("""\{\{([A-Za-z]+)\}\}""")

    fun load(name: String): String {
        val path = "templates/$name"
        val stream = Templates::class.java.getResourceAsStream(path)
            ?: error("Template not found on the classpath: $path")
        return stream.use { it.readBytes().decodeToString() }
    }

    fun render(template: String, values: Map<String, String>): String {
        val rendered = PLACEHOLDER.replace(template) { match ->
            val key = match.groupValues[1]
            values[key] ?: throw IllegalArgumentException("No value for placeholder {{$key}}")
        }
        check("{{" !in rendered) { "Unrendered placeholder left in the output" }
        return rendered
    }
}
