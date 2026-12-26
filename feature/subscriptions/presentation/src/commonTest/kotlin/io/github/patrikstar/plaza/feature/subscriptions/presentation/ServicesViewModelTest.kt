package io.github.patrikstar.plaza.feature.subscriptions.presentation

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation.SubscriptionsRoute
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesIntent
import io.github.patrikstar.plaza.feature.subscriptions.presentation.services.ServicesViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

class ServicesViewModelTest : MainDispatcherTest() {
    private val navigator = Navigator(Home)
    private val viewModel by lazy { ServicesViewModel(FakeSubscriptionsRepository(), navigator) }

    private fun names() = viewModel.state.value.services.map { it.name }

    @Test
    fun searchesByNameInAnyCase() {
        assertEquals(listOf("Netflix", "Strava"), names())

        viewModel.onIntent(ServicesIntent.QueryChanged(" FLIX "))
        assertEquals(listOf("Netflix"), names())
        viewModel.onIntent(ServicesIntent.ServiceClicked("netflix"))
        assertEquals(SubscriptionsRoute.Form(serviceId = "netflix"), navigator.current)
    }

    @Test
    fun whatIsNotFoundIsAddedByHand() {
        viewModel.onIntent(ServicesIntent.QueryChanged("Gym "))
        assertEquals(emptyList(), names())

        viewModel.onIntent(ServicesIntent.OtherClicked)
        assertEquals(SubscriptionsRoute.Form(name = "Gym"), navigator.current)
    }
}
