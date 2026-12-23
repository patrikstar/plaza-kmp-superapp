package io.github.patrikstar.plaza.feature.applock.presentation.pin

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import io.github.patrikstar.plaza.feature.applock.presentation.PinDigits
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.PinGoal
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/** Creates, changes or removes the PIN, depending on the goal; a full PIN is taken at once, without a button. */
public class EnterPinViewModel internal constructor(
    @InjectedParam private val goal: PinGoal,
    private val appLock: AppLock,
    private val repository: AppLockRepository,
    private val navigator: Navigator,
) : MviViewModel<EnterPinUiState, EnterPinIntent, EnterPinEffect>(
    EnterPinUiState(step = if (goal == PinGoal.Create) PinStep.New else PinStep.Current),
) {

    private val digits = PinDigits()
    private var newPin = ""
    private var isBiometricsAvailable = false
    private var isBusy = false

    override fun onIntent(intent: EnterPinIntent) {
        when (intent) {
            is EnterPinIntent.BiometricsChecked -> isBiometricsAvailable = intent.isAvailable
            is EnterPinIntent.DigitClicked -> addDigit(intent.digit)
            EnterPinIntent.BackspaceClicked -> {
                digits.removeLast()
                reduce { copy(pin = PinEntry(digits.value.length)) }
            }
            EnterPinIntent.BiometricsAccepted -> runBusy {
                repository.setBiometrics(isOn = true).onSuccess { navigator.back() }.onError(::showError)
            }
            EnterPinIntent.BiometricsDeclined, EnterPinIntent.BackClicked -> navigator.back()
        }
    }

    private fun addDigit(digit: Int) {
        if (isBusy) return
        digits.add(digit)
        reduce { copy(pin = PinEntry(digits.value.length)) }
        if (digits.isFull) onPin(digits.take())
    }

    private fun onPin(pin: String) {
        when (currentState.step) {
            PinStep.Current -> runBusy { checkCurrent(pin) }
            PinStep.New -> {
                newPin = pin
                show(PinStep.Repeat)
            }
            PinStep.Repeat -> if (pin == newPin) runBusy { save(pin) } else show(PinStep.New, PinError.Mismatch)
            PinStep.OfferBiometrics -> Unit
        }
    }

    private suspend fun checkCurrent(pin: String) {
        appLock.checkPin(pin)
            .onSuccess { check ->
                when (check) {
                    PinCheck.Accepted -> if (goal == PinGoal.TurnOff) turnOff() else show(PinStep.New)
                    is PinCheck.Wrong -> show(PinStep.Current, PinError.Wrong(check.attemptsLeft))
                    // The session is ending, and this screen with it.
                    PinCheck.NoAttemptsLeft -> show(PinStep.Current)
                }
            }
            .onError { error ->
                show(PinStep.Current)
                showError(error)
            }
    }

    private suspend fun turnOff() {
        repository.removePin().onSuccess { navigator.back() }.onError(::showError)
    }

    private suspend fun save(pin: String) {
        repository.setPin(pin)
            .onSuccess {
                if (goal == PinGoal.Create && isBiometricsAvailable) {
                    show(PinStep.OfferBiometrics)
                } else {
                    navigator.back()
                }
            }
            .onError { error ->
                show(PinStep.New)
                showError(error)
            }
    }

    private fun show(step: PinStep, error: PinError? = null) {
        reduce { EnterPinUiState(step, PinEntry(error = error)) }
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                isBusy = false
            }
        }
    }
}
