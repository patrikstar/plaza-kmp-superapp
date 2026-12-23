package io.github.patrikstar.plaza.feature.banking.presentation.navigation

/** Opens Settings from the app bar of the main screen. Banking knows no such feature: the app graph implements this (ADR-025). */
public fun interface OpenSettings {
    public fun open()
}
