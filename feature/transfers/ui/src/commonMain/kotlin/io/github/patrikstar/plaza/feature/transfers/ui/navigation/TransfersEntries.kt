package io.github.patrikstar.plaza.feature.transfers.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.presentation.person.PersonTransfer
import io.github.patrikstar.plaza.feature.transfers.ui.payment.PaymentDetailsRoute
import io.github.patrikstar.plaza.feature.transfers.ui.person.PersonTransferRoute
import io.github.patrikstar.plaza.feature.transfers.ui.send.SendMoneyRoute
import io.github.patrikstar.plaza.feature.transfers.ui.transfer.TransferRoute

/** Every `TransfersRoute` needs an entry here: a missing one crashes at runtime ("Unknown screen"). */
public fun EntryProviderScope<Route>.transfersEntries() {
    entry<TransfersRoute.BetweenAccounts> { route -> TransferRoute(route) }
    entry<TransfersRoute.SendMoney> { route -> SendMoneyRoute(route) }
    entry<TransfersRoute.PaymentDetails> { route -> PaymentDetailsRoute(paymentId = route.paymentId) }
    entry<TransfersRoute.WithPerson> { route -> PersonTransferRoute(PersonTransfer(route.personId, route.personName)) }
    entry<TransfersRoute.PayRequest> { route ->
        PersonTransferRoute(PersonTransfer(route.personId, route.personName, requestId = route.transferId))
    }
    entry<TransfersRoute.PayHeld> { route ->
        PersonTransferRoute(PersonTransfer(route.personId, route.personName, held = route))
    }
}
