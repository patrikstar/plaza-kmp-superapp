package io.github.patrikstar.plaza.feature.loans.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.whileSignedIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Keeps the loans as the server has them while somebody is signed in, without a screen. */
internal class LoansBackground(
    private val currentUser: CurrentUser,
    private val repository: ServerLoansRepository,
) {
    fun start(scope: CoroutineScope) {
        scope.launch { currentUser.whileSignedIn { repository.run() } }
    }
}
