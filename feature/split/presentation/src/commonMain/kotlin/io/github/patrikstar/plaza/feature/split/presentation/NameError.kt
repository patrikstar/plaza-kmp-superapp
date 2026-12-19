package io.github.patrikstar.plaza.feature.split.presentation

/** A person's or a group's name in a form. [code]: ADR-009 field validation code. */
public enum class NameError(public val code: String) {
    Required("validation.required"),
    TooLong("validation.too_long"),

    /** Another member of the group already has this name: nobody could tell them apart. */
    Duplicate("validation.duplicate"),
}

/** Group and member names fit one line of a list row. */
public const val NAME_MAX_LENGTH: Int = 40

internal fun validateName(name: String, takenNames: Collection<String> = emptyList()): NameError? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> NameError.Required
        trimmed.length > NAME_MAX_LENGTH -> NameError.TooLong
        takenNames.any { it.trim().equals(trimmed, ignoreCase = true) } -> NameError.Duplicate
        else -> null
    }
}
