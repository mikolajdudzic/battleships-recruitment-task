package jd.mg.ships.log

import kotlin.test.Test
import kotlin.test.assertEquals

/** Texts and lines that break the shape of spec 8: line ending, spacing, keywords, missing fields, time of day. */
class GameLogParserRejectionTest {
    private val place = "19:59:48.680 place-ship: size=5 pos=(9,3) dir=vertical"

    @Test
    fun `empty text is rejected as a defect of the whole text`() {
        assertEquals(0, parseFailureLine(""))
    }

    @Test
    fun `text without the final line feed is rejected as a defect of the whole text`() {
        assertEquals(0, parseFailureLine(place))
    }

    @Test
    fun `a carriage return is rejected`() {
        assertEquals(1, parseFailureLine("$place\r\n"))
    }

    @Test
    fun `an empty line is rejected with its line number`() {
        assertEquals(2, parseFailureLine("$place\n\n$place\n"))
    }

    @Test
    fun `a wrong keyword is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-shp: size=5 pos=(9,3) dir=vertical")))
    }

    @Test
    fun `a keyword in capital letters is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 Place-ship: size=5 pos=(9,3) dir=vertical")))
    }

    @Test
    fun `a double space between fields is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-ship: size=5  pos=(9,3) dir=vertical")))
    }

    @Test
    fun `a missing field is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-ship: size=5 pos=(9,3)")))
    }

    @Test
    fun `hour 24 is rejected on the second line of a text`() {
        assertEquals(2, parseFailureLine("$place\n24:00:00.000 shot: pos=(0,2) result=miss\n"))
    }

    @Test
    fun `minute 60 is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:60:48.680 shot: pos=(0,2) result=miss")))
    }
}
