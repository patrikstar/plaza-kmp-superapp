package io.github.patrikstar.plaza.feature.applock.presentation.lock

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.applock.domain.LockProtection
import io.github.patrikstar.plaza.feature.applock.domain.LockStatus
import io.github.patrikstar.plaza.feature.applock.domain.PinCheck
import io.github.patrikstar.plaza.feature.applock.presentation.PinDigits
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The lock over the whole app. One for the app's window, not for a screen: it is there before the first one opens. */
public class LockViewModel internal constructor(
    private val appLock: AppLock,
    // The first frame must already be locked: it can't wait for a flow.
) : MviViewModel<LockUiState, LockIntent, LockEffect>(
    LockUiState().with(appLock.status.value, appLock.protection.value),
) {

    private val digits = PinDigits()
    private var isChecking = false

    init {
        viewModelScope.launch {
            combine(appLock.status, appLock.protection, ::Pair).collect { (status, protection) ->
                if (status != LockStatus.Locked) forgetInput()
                reduce { with(status, protection) }
            }
        }
    }

    override fun onIntent(intent: LockIntent) {
        when (intent) {
            LockIntent.UserActed -> appLock.onUserAction()
            LockIntent.AppShown -> appLock.onForeground()
            LockIntent.AppHidden -> appLock.onBackground()
            LockIntent.StayClicked -> appLock.stay()
            LockIntent.LogOutClicked -> appLock.endSession()
            is LockIntent.DigitClicked -> addDigit(intent.digit)
            LockIntent.BackspaceClicked -> {
                digits.removeLast()
                reduce { copy(pin = PinEntry(digits.value.length)) }
            }
            LockIntent.BiometricsAccepted -> appLock.unlock()
            LockIntent.ForgotPinClicked -> showDialog(LockDialog.ConfirmForgotPin)
            LockIntent.ForgotPinConfirmed -> {
                dismiss<LockDialog.ConfirmForgotPin>()
                appLock.endSession()
            }
        }
    }

    private fun addDigit(digit: Int) {
        if (isChecking || currentState.stage != LockStage.Locked) return
        digits.add(digit)
        reduce { copy(pin = PinEntry(digits.value.length)) }
        if (digits.isFull) check(digits.take())
    }

    private fun check(pin: String) {
        isChecking = true
        viewModelScope.launch {
            try {
                appLock.checkPin(pin)
                    .onSuccess { check ->
                        val error = (check as? PinCheck.Wrong)?.let { PinError.Wrong(it.attemptsLeft) }
                        reduce { copy(pin = PinEntry(error = error)) }
                    }
                    .onError { error ->
                        reduce { copy(pin = PinEntry()) }
                        showError(error)
                    }
            } finally {
                isChecking = false
            }
        }
    }

    private fun forgetInput() {
        digits.take()
        dismiss<LockDialog.ConfirmForgotPin>()
        reduce { copy(pin = PinEntry()) }
    }
}

private fun LockUiState.with(status: LockStatus, protection: LockProtection) = copy(
    stage = when (status) {
        LockStatus.Open -> LockStage.Open
        is LockStatus.Asking -> LockStage.Asking
        LockStatus.Locked -> LockStage.Locked
        LockStatus.Closing -> LockStage.Closing
    },
    secondsLeft = (status as? LockStatus.Asking)?.secondsLeft ?: 0,
    hasPin = protection.hasPin,
    isBiometricsOn = protection.isBiometricsOn,
)
