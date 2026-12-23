package io.github.patrikstar.plaza.feature.auth.api

import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.Flow

/** Where whoever is signed in lives (ADR-044). Works offline. */
public interface ResidenceSource {
    /** `null` while signed out, and until the first contact with the server after an update from an app that didn't know it. */
    public val country: Flow<Country?>
}
