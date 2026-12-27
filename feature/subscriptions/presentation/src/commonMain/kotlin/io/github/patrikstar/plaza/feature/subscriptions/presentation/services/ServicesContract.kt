package io.github.patrikstar.plaza.feature.subscriptions.presentation.services

import io.github.patrikstar.plaza.feature.subscriptions.presentation.ServiceMarkUi
import io.github.patrikstar.plaza.feature.subscriptions.presentation.SubscriptionCategoryUi

/** @property services those that match [query], by name. */
public data class ServicesUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val services: List<ServiceItem> = emptyList(),
)

public data class ServiceItem(val name: String, val category: SubscriptionCategoryUi, val mark: ServiceMarkUi)

public sealed interface ServicesIntent {
    public data class QueryChanged(val query: String) : ServicesIntent
    public data class ServiceClicked(val serviceId: String) : ServicesIntent

    /** Something that isn't here; what was searched for becomes its name. */
    public data object OtherClicked : ServicesIntent
    public data object BackClicked : ServicesIntent
}

public sealed interface ServicesEffect
