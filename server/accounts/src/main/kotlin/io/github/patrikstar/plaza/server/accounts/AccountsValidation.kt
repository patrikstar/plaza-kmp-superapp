package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsRules
import io.github.patrikstar.plaza.feature.accounts.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.accounts.contract.OpenAccountRequest
import io.github.patrikstar.plaza.server.common.textError
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import java.util.UUID

/** @property kind one of [AccountKinds]. */
internal class ValidAccount(val name: String, val currency: Currency, val kind: String)

internal class ValidCard(val accountId: UUID, val network: String, val name: String?)

internal fun OpenAccountRequest.validated(): ValidAccount {
    val name = name.trim()
    val errors = listOfNotNull(
        textError(name, AccountsRules.MAX_ACCOUNT_NAME_LENGTH)?.let { FieldError("name", it) },
        currencyError(currency)?.let { FieldError("currency", it) },
        FieldError("kind", ValidationCodes.INVALID_FORMAT).takeIf { kind !in OPENED_BY_THEIR_OWNER },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ValidAccount(name, bankCurrency(currency), kind)
}

private val OPENED_BY_THEIR_OWNER = setOf(AccountKinds.CURRENT, AccountKinds.SAVINGS)

internal fun IssueCardRequest.validated(): ValidCard {
    val name = name?.trim()?.ifEmpty { null }
    val errors = listOfNotNull(
        FieldError("network", ValidationCodes.INVALID_FORMAT).takeIf { network !in AccountsRules.CARD_NETWORKS },
        name?.let { textError(it, AccountsRules.MAX_CARD_NAME_LENGTH) }?.let { FieldError("name", it) },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ValidCard(uuid(accountId), network, name)
}

internal fun requireCurrency(field: String, code: String): Currency {
    currencyError(code)?.let { throw validationFailed(listOf(FieldError(field, it))) }
    return bankCurrency(code)
}

private fun currencyError(code: String): String? =
    ValidationCodes.INVALID_FORMAT.takeIf { code !in AccountsRules.CURRENCIES }
