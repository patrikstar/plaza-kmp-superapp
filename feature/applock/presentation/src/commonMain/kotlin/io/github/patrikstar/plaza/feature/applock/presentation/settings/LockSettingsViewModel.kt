package io.github.patrikstar.plaza.feature.applock.presentation.settings

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.AppLockRoute
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal
import kotlinx.coroutines.launch

public class LockSettingsViewModel internal constructor(
    appLock: AppLock,
    private val repository: AppLockRepository,
    private val navigator: Navigator,
) : MviViewModel<LockSettingsUiState, LockSettingsIntent, LockSettingsEffect>(appLock.protection.value.toUiState()) {

    init {
        viewModelScope.launch { appLock.protection.collect { protection -> reduce { protection.toUiState() } } }
    }

    override fun onIntent(intent: LockSettingsIntent) {
        when (intent) {
            LockSettingsIntent.LockToggled -> enterPin(if (currentState.isLockOn) PinGoal.TurnOff else PinGoal.Create)
            LockSettingsIntent.ChangePinClicked -> enterPin(PinGoal.Change)
            LockSettingsIntent.BiometricsToggled -> viewModelScope.launch {
                repository.setBiometrics(!currentState.isBiometricsOn).onError(::showError)
            }
            LockSettingsIntent.BackClicked -> navigator.back()
        }
    }

    private fun enterPin(goal: PinGoal) {
        navigator.navigate(AppLockRoute.EnterPin(goal))
    }
}

private fun LockProtection.toUiState() = LockSettingsUiState(isLockOn = hasPin, isBiometricsOn = isBiometricsOn)
