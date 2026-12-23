package io.github.patrikstar.plaza.feature.applock.presentation.offer

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.AppLockRoute
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal

public class LockOfferViewModel internal constructor(
    private val navigator: Navigator,
) : MviViewModel<LockOfferUiState, LockOfferIntent, LockOfferEffect>(LockOfferUiState) {

    override fun onIntent(intent: LockOfferIntent) {
        when (intent) {
            // Takes the offer's place: once there is a PIN, nothing should lead back to the offer.
            LockOfferIntent.CreatePinClicked -> navigator.replaceCurrent(AppLockRoute.EnterPin(PinGoal.Create))
            LockOfferIntent.LaterClicked -> navigator.back()
        }
    }
}
