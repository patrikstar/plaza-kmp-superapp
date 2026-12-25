package io.github.patrikstar.plaza.feature.accounts.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** For as long as the app lives: while somebody is signed in, the copy of their accounts follows the server. */
internal class AccountsBackground(
    private val currentUser: CurrentUser,
    private val sync: AccountsSync,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.id.collectLatest { userId -> if (userId != null) sync.run() }
        }
    }
}
