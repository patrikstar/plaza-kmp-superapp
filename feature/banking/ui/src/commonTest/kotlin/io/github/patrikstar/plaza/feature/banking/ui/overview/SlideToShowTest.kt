package io.github.patrikstar.plaza.feature.banking.ui.overview

import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewSlide
import io.github.patrikstar.plaza.feature.banking.ui.card.previewFace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SlideToShowTest {

    private val euro = account("eur")
    private val dollar = account("usd")
    private val hryvnia = account("uah")
    private val card = OverviewSlide.Card(previewFace, "eur", "Currency account", "EUR")

    @Test
    fun closingTheLastAccountShowsTheOneBeforeIt() {
        assertEquals(
            dollar.key,
            slideAfter(listOf(euro, dollar, hryvnia), inFront = hryvnia, now = listOf(euro, dollar)),
        )
    }

    @Test
    fun closingTheFirstAccountShowsTheNextOne() {
        assertEquals(dollar.key, slideAfter(listOf(euro, dollar), inFront = euro, now = listOf(dollar)))
    }

    @Test
    fun closingAnAccountWithItsCardShowsAnAccount() {
        assertEquals(
            dollar.key,
            slideAfter(listOf(dollar, euro, card), inFront = euro, now = listOf(dollar)),
        )
    }

    @Test
    fun theSlideInFrontStaysWhenAnotherOneGoes() {
        assertEquals(hryvnia.key, slideAfter(listOf(euro, hryvnia), inFront = hryvnia, now = listOf(hryvnia)))
        assertEquals(
            OverviewSlide.OpenAccount.key,
            slideAfter(listOf(euro, hryvnia), inFront = OverviewSlide.OpenAccount, now = listOf(euro)),
        )
    }

    @Test
    fun aNewAccountOrCardComesToTheFront() {
        assertEquals(dollar.key, slideAfter(listOf(euro), inFront = euro, now = listOf(euro, dollar)))
        assertEquals(card.key, slideAfter(listOf(euro), inFront = euro, now = listOf(euro, card)))
    }

    @Test
    fun theWayToOneMoreAccountIsNotNews() {
        val slides = listOf(euro, OverviewSlide.OpenAccount)

        assertEquals(euro.key, slideToShow(known = listOf(euro.key), inFront = euro.key, slides = slides))
    }

    @Test
    fun theFirstTimeThereIsNothingToMoveTo() {
        assertNull(slideToShow(known = listOf(euro.key), inFront = null, slides = listOf(euro)))
    }

    private fun slideAfter(before: List<OverviewSlide>, inFront: OverviewSlide, now: List<OverviewSlide>): String? =
        slideToShow(known = before.map { it.key }, inFront = inFront.key, slides = now + OverviewSlide.OpenAccount)

    private fun account(id: String) = OverviewSlide.Account(id, id, "UA90 … 6789", "0", id.uppercase())
}
