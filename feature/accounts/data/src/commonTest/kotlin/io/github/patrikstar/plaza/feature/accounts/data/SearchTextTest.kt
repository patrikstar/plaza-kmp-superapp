package io.github.patrikstar.plaza.feature.accounts.data

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTextTest {

    @Test
    fun foldsCaseInBothAlphabets() {
        assertEquals("green basket", SearchText.fold("Green BASKET"))
        assertEquals("тарас бондар", SearchText.fold("Тарас БОНДАР"))
    }

    @Test
    fun foldsAccentsWrittenAsOneLetterOrTwo() {
        assertEquals("cafe", SearchText.fold("Café"))
        assertEquals("cafe", SearchText.fold("Cafe\u0301"))
        assertEquals(SearchText.fold("Андрій"), SearchText.fold("Андріи\u0306"))
        assertEquals("lodz", SearchText.fold("Łódź"))
    }

    @Test
    fun anyApostropheIsTheSame() {
        assertEquals(SearchText.fold("Мар'яна"), SearchText.fold("Мар’яна"))
        assertEquals(SearchText.fold("Мар'яна"), SearchText.fold("Марʼяна"))
    }

    @Test
    fun spacesAreTrimmedAndCollapsed() {
        assertEquals("pizza corner", SearchText.fold("  Pizza \u00A0 Corner "))
        assertEquals("", SearchText.fold("   "))
    }

    @Test
    fun aTitleAndItsPurposeStayApart() {
        assertEquals("olena\ndinner", SearchText.of("Olena", "Dinner"))
        assertEquals("olena", SearchText.of("Olena", purpose = null))
        assertEquals("olena", SearchText.of("Olena", purpose = " "))
    }
}
