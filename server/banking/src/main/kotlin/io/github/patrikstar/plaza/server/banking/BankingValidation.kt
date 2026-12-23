package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.feature.banking.contract.BankingRules
import io.github.patrikstar.plaza.feature.banking.contract.IssueCardRequest
import io.github.patrikstar.plaza.feature.banking.contract.OpenAccountRequest
import io.github.patrikstar.plaza.feature.banking.contract.PaymentRequest
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.ktor.http.HttpStatusCode
import java.util.UUID

internal class ValidAccount(val name: String, val currency: Currency)

internal class ValidCard(val accountId: UUID, val network: String, val name: String?)

internal class ValidPayment(
    val fromAccountId: UUID,
    val recipientName: String,
    val recipient: RecipientNumber,
    val amountMinor: Long,
    val purpose: String?,
    val reference: String?,
    val saveRecipient: Boolean,
    val code: String?,
)

internal fun OpenAccountRequest.validated(): ValidAccount {
    val name = name.trim()
    val errors = listOfNotNull(
        textError(name, BankingRules.MAX_ACCOUNT_NAME_LENGTH)?.let { FieldError("name", it) },
        currencyError(currency)?.let { FieldError("currency", it) },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ValidAccount(name, bankCurrency(currency))
}

internal fun IssueCardRequest.validated(): ValidCard {
    val name = name?.trim()?.ifEmpty { null }
    val errors = listOfNotNull(
        FieldError("network", ValidationCodes.INVALID_FORMAT).takeIf { network !in BankingRules.CARD_NETWORKS },
        name?.let { textError(it, BankingRules.MAX_CARD_NAME_LENGTH) }?.let { FieldError("name", it) },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ValidCard(uuid(accountId), network, name)
}

internal fun PaymentRequest.validated(): ValidPayment {
    val name = recipientName.trim()
    val number = RecipientNumber.of(recipient)
    val purpose = purpose?.trim()?.ifEmpty { null }
    val errors = listOfNotNull(
        textError(name, BankingRules.MAX_RECIPIENT_NAME_LENGTH)?.let { FieldError("recipientName", it) },
        FieldError("recipient", ValidationCodes.INVALID_FORMAT).takeIf { number == null },
        amountError(amountMinor)?.let { FieldError("amountMinor", it) },
        purpose?.let { textError(it, BankingRules.MAX_PURPOSE_LENGTH) }?.let { FieldError("purpose", it) },
        reference?.let { textError(it, BankingRules.MAX_REFERENCE_LENGTH) }?.let { FieldError("reference", it) },
    )
    if (number == null || errors.isNotEmpty()) throw validationFailed(errors)
    return ValidPayment(uuid(fromAccountId), name, number, amountMinor, purpose, reference, saveRecipient, code)
}

internal fun requireAmount(amountMinor: Long) {
    amountError(amountMinor)?.let { throw validationFailed(listOf(FieldError("amountMinor", it))) }
}

internal fun requireCurrency(field: String, code: String): Currency {
    currencyError(code)?.let { throw validationFailed(listOf(FieldError(field, it))) }
    return bankCurrency(code)
}

internal fun uuid(value: String): UUID = parseUuid(value)
    ?: throw ApiException(HttpStatusCode.BadRequest, ApiErrorCodes.REQUEST_MALFORMED, "'$value' is not a UUID")

private fun amountError(amountMinor: Long): String? = ValidationCodes.INVALID_FORMAT.takeIf { amountMinor <= 0 }

private fun currencyError(code: String): String? =
    ValidationCodes.INVALID_FORMAT.takeIf { code !in BankingRules.CURRENCIES }

private fun textError(text: String, maxLength: Int): String? = when {
    text.isEmpty() -> ValidationCodes.REQUIRED
    text.length > maxLength -> ValidationCodes.TOO_LONG
    text.any(Char::isISOControl) -> ValidationCodes.INVALID_FORMAT
    else -> null
}
