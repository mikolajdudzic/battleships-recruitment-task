package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FleetPlacementTest {
    private fun ship(size: Int, x: Int, y: Int) = ShipPlacement(size, Position(x, y), HORIZONTAL)

    /**
     * Valid default fleet: horizontal ships in rows 0, 2, 4, 6 and 8, one-cell gaps everywhere.
     * Row = y, column = x, digit = ship size, `.` = empty.
     *
     * ```
     * 55555.4444
     * ..........
     * 4444.333..
     * ..........
     * 333.333...
     * ..........
     * 22.22.22..
     * ..........
     * 22........
     * ..........
     * ```
     */
    private val defaultLayout =
        listOf(
            ship(5, 0, 0),
            ship(4, 6, 0),
            ship(4, 0, 2),
            ship(3, 5, 2),
            ship(3, 0, 4),
            ship(3, 4, 4),
            ship(2, 0, 6),
            ship(2, 3, 6),
            ship(2, 6, 6),
            ship(2, 0, 8),
        )

    @Test
    fun `new placement is empty, incomplete and has the whole fleet remaining`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        assertEquals(emptyList(), placement.accepted)
        assertEquals(RulesConfig.DEFAULT.fleet, placement.remainingShipSizes)
        assertFalse(placement.isComplete)
    }

    @Test
    fun `valid ship is accepted and updates accepted and remaining`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        val first = ship(4, 0, 0)
        assertTrue(placement.place(first))
        assertEquals(listOf(first), placement.accepted)
        assertEquals(listOf(5, 4, 3, 3, 3, 2, 2, 2, 2), placement.remainingShipSizes)
        assertFalse(placement.isComplete)
    }

    @Test
    fun `accepted ships are kept in acceptance order`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        val a = ship(2, 0, 0)
        val b = ship(5, 0, 2)
        val c = ship(3, 0, 4)
        assertTrue(placement.place(a))
        assertTrue(placement.place(b))
        assertTrue(placement.place(c))
        assertEquals(listOf(a, b, c), placement.accepted)
        assertEquals(listOf(4, 4, 3, 3, 2, 2, 2), placement.remainingShipSizes)
    }

    @Test
    fun `invalid ship returns false and changes nothing`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        val first = ship(2, 0, 0)
        assertTrue(placement.place(first))
        val remainingBefore = placement.remainingShipSizes

        val invalid =
            listOf(
                ship(2, 2, 0),
                ship(2, 0, 1),
                ShipPlacement(2, Position(1, 0), VERTICAL),
                ship(5, 6, 5),
                ship(1, 5, 5),
            )
        for (bad in invalid) {
            assertFalse(placement.place(bad), "should be rejected: $bad")
            assertEquals(listOf(first), placement.accepted)
            assertEquals(remainingBefore, placement.remainingShipSizes)
            assertFalse(placement.isComplete)
        }
    }

    @Test
    fun `size can be placed only as many times as it occurs in the fleet`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        assertTrue(placement.place(ship(5, 0, 0)))
        assertFalse(placement.place(ship(5, 0, 2)))
        assertEquals(1, placement.accepted.size)
    }

    @Test
    fun `corner touch is accepted by the placement phase`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        assertTrue(placement.place(ship(4, 0, 6)))
        assertTrue(placement.place(ship(4, 4, 5)))
    }

    @Test
    fun `placement after a rejected ship can still succeed`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        assertTrue(placement.place(ship(3, 0, 0)))
        assertFalse(placement.place(ship(3, 3, 0)))
        assertTrue(placement.place(ship(3, 5, 0)))
        assertEquals(listOf(5, 4, 4, 3, 2, 2, 2, 2), placement.remainingShipSizes)
    }

    @Test
    fun `placement is complete after the whole default fleet is accepted`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        defaultLayout.forEachIndexed { index, ship ->
            assertFalse(placement.isComplete, "complete too early before ship $index")
            assertTrue(placement.place(ship), "ship $index should be valid: $ship")
        }
        assertTrue(placement.isComplete)
        assertEquals(emptyList(), placement.remainingShipSizes)
        assertEquals(defaultLayout, placement.accepted)
    }

    @Test
    fun `complete placement rejects any further ship`() {
        val placement = FleetPlacement(RulesConfig.DEFAULT)
        defaultLayout.forEach { placement.place(it) }
        assertFalse(placement.place(ship(2, 5, 8)))
        assertEquals(10, placement.accepted.size)
        assertTrue(placement.isComplete)
    }

    @Test
    fun `placement on a 6x4 board uses its own bounds`() {
        val config = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(5, 4))
        val placement = FleetPlacement(config)
        assertFalse(placement.place(ShipPlacement(5, Position(0, 0), VERTICAL)))
        assertTrue(placement.place(ShipPlacement(5, Position(1, 0), HORIZONTAL)))
        assertFalse(placement.place(ShipPlacement(4, Position(5, 0), VERTICAL)))
        assertFalse(placement.place(ShipPlacement(4, Position(0, 1), VERTICAL)))
        assertEquals(listOf(4), placement.remainingShipSizes)
        assertTrue(placement.place(ShipPlacement(4, Position(0, 2), HORIZONTAL)))
        assertTrue(placement.isComplete)
    }
}
