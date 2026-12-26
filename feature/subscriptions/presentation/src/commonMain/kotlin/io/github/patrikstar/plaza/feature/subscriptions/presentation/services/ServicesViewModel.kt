package io.github.patrikstar.plaza.feature.subscriptions.presentation.services

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toMark
import io.github.patrikstar.plaza.feature.subscriptions.presentation.toUi

/** The catalogue of known services (ADR-052). There are few, so the search needs no server. */
public class ServicesViewModel internal constructor(
    repository: SubscriptionsRepository,
    private val navigator: Navigator,
) : MviViewModel<ServicesUiState, ServicesIntent, ServicesEffect>(ServicesUiState()) {

    private var all = emptyList<SubscriptionService>()

    init {
        repository.observeServices().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { services ->
                all = services
                reduce { copy(isLoading = false, services = matching(query)) }
            },
        )
    }

    override fun onIntent(intent: ServicesIntent) {
        when (intent) {
            is ServicesIntent.QueryChanged ->
                reduce { copy(query = intent.query, services = matching(intent.query)) }
            is ServicesIntent.ServiceClicked ->
                navigator.navigate(SubscriptionsRoute.Form(serviceId = intent.serviceId))
            ServicesIntent.OtherClicked ->
                navigator.navigate(SubscriptionsRoute.Form(name = currentState.query.trim()))
            ServicesIntent.BackClicked -> navigator.back()
        }
    }

    private fun matching(query: String): List<ServiceItem> =
        all.filter { it.name.contains(query.trim(), ignoreCase = true) }
            .map { ServiceItem(it.name, it.category.toUi(), it.toMark()) }
}
