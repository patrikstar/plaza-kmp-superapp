package io.github.patrikstar.plaza.feature.accounts.presentation

/** 1000 -> "10%", 250 -> "2.5%": a yearly rate in hundredths of a percent. */
public fun rateText(basisPoints: Int): String {
    val fraction = (basisPoints % BASIS_POINTS_IN_PERCENT).toString().padStart(2, '0').trimEnd('0')
    val whole = basisPoints / BASIS_POINTS_IN_PERCENT
    return if (fraction.isEmpty()) "$whole%" else "$whole.$fraction%"
}

private const val BASIS_POINTS_IN_PERCENT = 100
