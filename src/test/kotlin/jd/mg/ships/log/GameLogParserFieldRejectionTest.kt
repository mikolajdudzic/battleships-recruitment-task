package jd.mg.ships.log

import kotlin.test.Test
import kotlin.test.assertEquals

/** Lines whose fields break the grammar of spec 8: milliseconds, numbers, direction, result, `ship-size`, `pos`. */
class GameLogParserFieldRejectionTest {
    @Test
    fun `time without milliseconds is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48 shot: pos=(0,2) result=miss")))
    }

    @Test
    fun `a number with a non-digit is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-ship: size=4a pos=(9,3) dir=vertical")))
    }

    @Test
    fun `a negative number is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 shot: pos=(-1,2) result=miss")))
    }

    @Test
    fun `a number that does not fit an Int is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-ship: size=2147483648 pos=(9,3) dir=vertical")))
    }

    @Test
    fun `an unknown direction is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 place-ship: size=5 pos=(9,3) dir=diagonal")))
    }

    @Test
    fun `an unknown result is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 shot: pos=(0,2) result=splash")))
    }

    @Test
    fun `sunk without ship-size is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 shot: pos=(0,2) result=sunk")))
    }

    @Test
    fun `ship-size on a hit is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 enemy-shot: pos=(0,2) result=hit ship-size=2")))
    }

    @Test
    fun `ship-size on a miss is rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 shot: pos=(0,2) result=miss ship-size=2")))
    }

    @Test
    fun `spaces inside pos are rejected`() {
        assertEquals(1, parseFailureLine(lf("19:59:48.680 shot: pos=(0, 2) result=miss")))
    }
}
