package io.github.patrikstar.plaza.feature.kyc.presentation.navigation

/**
 * Opens the bank, where the first account is after an approval. The identity check knows no other feature (ADR-004): the
 * app graph implements this.
 */
public fun interface OpenBank {
    public fun open()
}
