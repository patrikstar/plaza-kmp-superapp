package io.github.patrikstar.plaza.feature.split.presentation.joincode

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.split.domain.JoinCode
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute

public class ScanCodeViewModel internal constructor(
    private val navigator: Navigator,
) : MviViewModel<ScanCodeUiState, ScanCodeIntent, ScanCodeEffect>(ScanCodeUiState()) {

    private var isFound = false

    override fun onIntent(intent: ScanCodeIntent) {
        when (intent) {
            ScanCodeIntent.BackClicked -> navigator.back()
            is ScanCodeIntent.CodeScanned -> onScanned(intent.text)
        }
    }

    private fun onScanned(text: String) {
        if (isFound) return
        val code = JoinCode.fromLink(text)
        if (code == null) {
            reduce { copy(isForeignCode = true) }
            return
        }
        isFound = true
        // Back from the group's screen leads to the groups, not to the camera.
        navigator.replaceCurrent(SplitRoute.JoinGroup(code.value))
    }
}
