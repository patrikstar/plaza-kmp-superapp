package io.github.patrikstar.plaza.screengenerator

/** A route argument, e.g. `groupId:String`. Only plain types: they cross into Swift unchanged (ADR-006). */
data class ScreenArg(val name: String, val type: String) {
    /** A value for tests and previews. */
    val sampleKotlin: String
        get() = when (type) {
            "String" -> "\"$name-1\""
            "Int" -> "1"
            "Long" -> "1L"
            "Boolean" -> "true"
            else -> error("Unsupported type $type")
        }

    /** The Swift type of the parameter as SKIE/Objective-C exports it. */
    val swiftType: String
        get() = when (type) {
            "String" -> "String"
            "Int" -> "Int32"
            "Long" -> "Int64"
            "Boolean" -> "Bool"
            else -> error("Unsupported type $type")
        }

    companion object {
        val SUPPORTED_TYPES: List<String> = listOf("String", "Int", "Long", "Boolean")
    }
}

/**
 * What `./gradlew newScreen -Pfeature=split -Pname=AddExpense -Pargs=groupId:String` asks for.
 *
 * @property feature the feature module folder, lowercase (`feature/split`).
 * @property name the screen name in PascalCase, without a "Screen" suffix.
 */
data class ScreenSpec(val feature: String, val name: String, val args: List<ScreenArg>) {

    init {
        require(FEATURE.matches(feature)) { "feature must be lowercase letters, e.g. split (got '$feature')" }
        require(NAME.matches(name)) { "name must be PascalCase, e.g. AddExpense (got '$name')" }
        require(!name.endsWith("Screen")) { "name must not end with 'Screen': the generator adds suffixes itself" }
        require(args.map { it.name }.distinct().size == args.size) { "argument names must be unique" }
    }

    val featurePascal: String get() = feature.replaceFirstChar(Char::uppercaseChar)
    val camelName: String get() = name.replaceFirstChar(Char::lowercaseChar)
    val snakeName: String get() = name.split(WORD_BOUNDARY).joinToString("_") { it.lowercase() }
    val packageSegment: String get() = name.lowercase()

    /** "AddExpense" -> "Add expense": the default English title. */
    val title: String
        get() = name.split(WORD_BOUNDARY).mapIndexed { index, word -> if (index == 0) word else word.lowercase() }
            .joinToString(" ")

    val basePackage: String get() = "io.github.patrikstar.plaza.feature.$feature"
    val basePath: String get() = "io/github/patrikstar/plaza/feature/$feature"

    companion object {
        private val FEATURE = Regex("[a-z][a-z0-9]*")
        private val NAME = Regex("[A-Z][A-Za-z0-9]*")
        private val ARG_NAME = Regex("[a-z][A-Za-z0-9]*")
        private val WORD_BOUNDARY = Regex("(?<=[a-z0-9])(?=[A-Z])")

        /** Parses `-Pargs=groupId:String,amount:Long` (blank or null = no arguments). */
        fun parse(feature: String, name: String, args: String?): ScreenSpec = ScreenSpec(
            feature = feature.trim(),
            name = name.trim(),
            args = args.orEmpty().split(',').map(String::trim).filter(String::isNotEmpty).map(::parseArg),
        )

        private fun parseArg(raw: String): ScreenArg {
            val parts = raw.split(':').map(String::trim)
            require(parts.size == 2) { "argument must be name:Type, e.g. groupId:String (got '$raw')" }
            val (name, type) = parts
            require(ARG_NAME.matches(name)) { "argument name must be camelCase (got '$name')" }
            require(type in ScreenArg.SUPPORTED_TYPES) {
                "argument type must be one of ${ScreenArg.SUPPORTED_TYPES} (got '$type')"
            }
            return ScreenArg(name, type)
        }
    }
}
