package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersRules
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.server.common.textError
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import java.util.UUID

internal data class ValidPayment(
    val fromAccountId: UUID,
    val recipientName: String,
    val recipient: RecipientNumber,
    val amountMinor: Long,
    val purpose: String?,
    val reference: String?,
    val saveRecipient: Boolean,
    val requestId: UUID?,
    val heldFor: UUID?,
    val heldTerms: String?,
    val code: String?,
)

internal class ValidMoneyRequest(val payerId: UUID, val amount: Money)

internal fun PaymentRequest.validated(): ValidPayment {
    val name = recipientName.trim()
    val number = RecipientNumber.of(recipient)
    val purpose = purpose?.trim()?.ifEmpty { null }
    val errors = listOfNotNull(
        textError(name, TransfersRules.MAX_RECIPIENT_NAME_LENGTH)?.let { FieldError("recipientName", it) },
        FieldError("recipient", ValidationCodes.INVALID_FORMAT).takeIf { number == null },
        amountError(amountMinor)?.let { FieldError("amountMinor", it) },
        purpose?.let { textError(it, TransfersRules.MAX_PURPOSE_LENGTH) }?.let { FieldError("purpose", it) },
        reference?.let { textError(it, TransfersRules.MAX_REFERENCE_LENGTH) }?.let { FieldError("reference", it) },
        // Only somebody in Plaza can be waited for, and a request for money is paid at once.
        FieldError("heldFor", ValidationCodes.INVALID_FORMAT)
            .takeIf { heldFor != null && (number?.personId == null || requestId != null) },
        heldTerms?.let { textError(it, TransfersRules.MAX_HELD_TERMS_LENGTH) }?.let { FieldError("heldTerms", it) },
        FieldError("heldTerms", ValidationCodes.INVALID_FORMAT).takeIf { heldTerms != null && heldFor == null },
    )
    if (number == null || errors.isNotEmpty()) throw validationFailed(errors)
    return ValidPayment(
        fromAccountId = uuid(fromAccountId),
        recipientName = name,
        recipient = number,
        amountMinor = amountMinor,
        purpose = purpose,
        reference = reference,
        // A person is found in the chat with them, not among account numbers.
        saveRecipient = saveRecipient && number.personId == null,
        requestId = requestId?.let(::uuid),
        heldFor = heldFor?.let(::uuid),
        heldTerms = heldTerms,
        code = code,
    )
}

internal fun MoneyRequest.validated(): ValidMoneyRequest {
    requireAmount(amountMinor)
    return ValidMoneyRequest(uuid(payerId), Money(amountMinor, requireCurrency("currency", currency)))
}

internal fun requireAmount(amountMinor: Long) {
    amountError(amountMinor)?.let { throw validationFailed(listOf(FieldError("amountMinor", it))) }
}

internal fun requireCurrency(field: String, code: String): Currency {
    if (code !in TransfersRules.CURRENCIES) {
        throw validationFailed(listOf(FieldError(field, ValidationCodes.INVALID_FORMAT)))
    }
    return bankCurrency(code)
}

private fun amountError(amountMinor: Long): String? = ValidationCodes.INVALID_FORMAT.takeIf { amountMinor <= 0 }
