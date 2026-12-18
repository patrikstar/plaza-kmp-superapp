package io.github.patrikstar.plaza.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class FirstGraphemeTest {

    @Test
    fun emptyStringGivesEmpty() {
        assertEquals("", "".firstGrapheme())
    }

    @Test
    fun plainLetter() {
        assertEquals("O", "Olena".firstGrapheme())
        assertEquals("Ю", "Юлія".firstGrapheme())
    }

    @Test
    fun combiningAccentStaysWithItsLetter() {
        assertEquals("e\u0301", "e\u0301lan".firstGrapheme())
    }

    @Test
    fun surrogatePairIsNotSplit() {
        assertEquals("😀", "😀 Smile".firstGrapheme())
    }

    @Test
    fun skinToneStaysWithEmoji() {
        assertEquals("👍🏽", "👍🏽ok".firstGrapheme())
    }

    @Test
    fun zwjSequenceIsOneCharacter() {
        assertEquals("👩‍👩‍👧", "👩‍👩‍👧 Family".firstGrapheme())
    }

    @Test
    fun variationSelectorStaysWithSymbol() {
        assertEquals("❤️", "❤️ Love".firstGrapheme())
    }

    @Test
    fun flagIsAPairOfRegionalIndicators() {
        assertEquals("🇺🇦", "🇺🇦🇵🇱".firstGrapheme())
    }

    @Test
    fun loneHighSurrogateIsReturnedAsIs() {
        assertEquals("\uD83D", "\uD83Dx".firstGrapheme())
    }
}
