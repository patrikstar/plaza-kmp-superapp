package io.github.patrikstar.plaza.feature.transfers.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Iban
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecipientTest {

    @Test
    fun anAccountTakesWhatItsCountryHoldsAndACardTakesAny() {
        val ukrainian = RecipientAccount.parse("UA213223130000026007233566001")!!
        val german = RecipientAccount.parse("DE89 3704 0044 0532 0130 00")!!
        val polish = RecipientAccount.parse(Iban.of("PL", "109010140000071219812874").value)!!
        val card = RecipientAccount.parse("4111 1111 1111 1111")

        assertTrue(ukrainian.accepts(Currency.UAH))
        assertTrue(ukrainian.accepts(Currency.EUR))
        assertTrue(german.accepts(Currency.EUR))
        assertFalse(german.accepts(Currency.UAH))
        assertFalse(polish.accepts(Currency.EUR))
        assertTrue(card is RecipientAccount.Card)
        assertTrue(card.accepts(Currency.UAH) && card.accepts(Currency.EUR))
    }

    @Test
    fun neitherAnIbanNorACardNumberIsNothing() {
        assertNull(RecipientAccount.parse("4111 1111 1111 1112"))
        assertNull(RecipientAccount.parse("12345"))
        assertNull(RecipientAccount.parse("hello"))
    }

    @Test
    fun largePaymentsNeedACode() {
        assertFalse(PaymentConfirmation.needsCode(Money(9_999_99, Currency.UAH)))
        assertTrue(PaymentConfirmation.needsCode(Money(10_000_00, Currency.UAH)))
        assertTrue(PaymentConfirmation.needsCode(Money(250_00, Currency.EUR)))
        assertEquals("Olena Kovalenko", RecipientName.normalize("  Olena   Kovalenko "))
        assertNull(RecipientName.normalize("   "))
    }
}
