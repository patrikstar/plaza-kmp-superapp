package io.github.patrikstar.plaza.core.presentation.format

/** 24-hour `14:05`: the format both of the app's languages use. */
public fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
