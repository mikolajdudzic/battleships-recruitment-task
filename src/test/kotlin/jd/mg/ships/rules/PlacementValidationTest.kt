package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlacementValidationTest {
    private val default = RulesConfig.DEFAULT
    private val small = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(5, 4, 2, 2))
    private val twos = RulesConfig(fleet = listOf(2, 2, 2))
    private val validation = PlacementValidation(default)

    private fun ship(size: Int, x: Int, y: Int, direction: Direction = HORIZONTAL) =
        ShipPlacement(size, Position(x, y), direction)

    // --- remainingShipSizeList ---

    @Test
    fun `remaining sizes of an empty fleet are the whole configured fleet`() {
        assertEquals(
            listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2),
            PlacementValidation(default).remainingShipSizeList(emptyList()),
        )
    }

    @Test
    fun `remaining sizes drop one occurrence per accepted ship and keep configuration order`() {
        val accepted = listOf(ship(4, 0, 0), ship(2, 0, 2))
        assertEquals(listOf(5, 4, 3, 3, 3, 2, 2, 2), PlacementValidation(default).remainingShipSizeList(accepted))
    }

    @Test
    fun `remaining sizes keep a non-descending configuration order`() {
        val config = RulesConfig(fleet = listOf(2, 3, 2, 5))
        assertEquals(listOf(3, 2, 5), PlacementValidation(config).remainingShipSizeList(listOf(ship(2, 0, 0))))
    }

    @Test
    fun `remaining sizes are empty when the whole fleet is accepted`() {
        val config = RulesConfig(fleet = listOf(3, 2))
        assertEquals(
            emptyList(),
            PlacementValidation(config).remainingShipSizeList(listOf(ship(3, 0, 0), ship(2, 0, 2))),
        )
    }

    // --- rule 1: isSizeRemaining ---

    @Test
    fun `size in the remaining fleet is accepted by rule 1`() {
        assertTrue(PlacementValidation(default).isSizeRemaining(emptyList(), ship(5, 0, 0)))
        assertTrue(PlacementValidation(default).isSizeRemaining(emptyList(), ship(2, 0, 0)))
    }

    @Test
    fun `size with a copy still remaining is accepted after placing one copy`() {
        assertTrue(PlacementValidation(default).isSizeRemaining(listOf(ship(4, 0, 0)), ship(4, 0, 2)))
    }

    @Test
    fun `exhausted size is rejected by rule 1`() {
        assertFalse(PlacementValidation(default).isSizeRemaining(listOf(ship(5, 0, 0)), ship(5, 0, 2)))
        val twoFours = listOf(ship(4, 0, 0), ship(4, 0, 2))
        assertFalse(PlacementValidation(default).isSizeRemaining(twoFours, ship(4, 0, 4)))
    }

    @Test
    fun `size not in the fleet is rejected by rule 1`() {
        assertFalse(PlacementValidation(default).isSizeRemaining(emptyList(), ship(1, 0, 0)))
        assertFalse(PlacementValidation(default).isSizeRemaining(emptyList(), ship(6, 0, 0)))
        assertFalse(PlacementValidation(default).isSizeRemaining(emptyList(), ship(0, 0, 0)))
    }

    // --- rule 2: fitsOnBoard (10x10) ---

    @Test
    fun `size 5 horizontal at 5,0 fits and at 6,0 does not on 10x10`() {
        assertTrue(PlacementValidation(default).fitsOnBoard(ship(5, 5, 0, HORIZONTAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(5, 6, 0, HORIZONTAL)))
    }

    @Test
    fun `size 4 vertical at 0,6 fits and at 0,7 does not on 10x10`() {
        assertTrue(PlacementValidation(default).fitsOnBoard(ship(4, 0, 6, VERTICAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(4, 0, 7, VERTICAL)))
    }

    @Test
    fun `negative coordinates do not fit`() {
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, -1, 0, HORIZONTAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, 0, -1, HORIZONTAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, -1, 0, VERTICAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, 0, -1, VERTICAL)))
    }

    @Test
    fun `start cell off the board in the other axis does not fit`() {
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, 0, 10, HORIZONTAL)))
        assertFalse(PlacementValidation(default).fitsOnBoard(ship(2, 10, 0, VERTICAL)))
    }

    @Test
    fun `ships ending exactly on the last row or column fit`() {
        assertTrue(PlacementValidation(default).fitsOnBoard(ship(2, 8, 9, HORIZONTAL)))
        assertTrue(PlacementValidation(default).fitsOnBoard(ship(2, 9, 8, VERTICAL)))
    }

    // --- rule 2: fitsOnBoard (6x4) ---

    @Test
    fun `6x4 size 5 horizontal at 1,0 fits and at 2,0 does not`() {
        assertTrue(PlacementValidation(small).fitsOnBoard(ship(5, 1, 0, HORIZONTAL)))
        assertFalse(PlacementValidation(small).fitsOnBoard(ship(5, 2, 0, HORIZONTAL)))
    }

    @Test
    fun `6x4 size 5 vertical does not fit anywhere`() {
        assertFalse(PlacementValidation(small).fitsOnBoard(ship(5, 0, 0, VERTICAL)))
    }

    @Test
    fun `6x4 size 4 vertical at 5,0 fits and at 0,1 does not`() {
        assertTrue(PlacementValidation(small).fitsOnBoard(ship(4, 5, 0, VERTICAL)))
        assertFalse(PlacementValidation(small).fitsOnBoard(ship(4, 0, 1, VERTICAL)))
    }

    @Test
    fun `6x4 horizontal ship on the last row fits`() {
        assertTrue(PlacementValidation(small).fitsOnBoard(ship(2, 4, 3, HORIZONTAL)))
        assertFalse(PlacementValidation(small).fitsOnBoard(ship(2, 5, 3, HORIZONTAL)))
        assertFalse(PlacementValidation(small).fitsOnBoard(ship(2, 0, 4, HORIZONTAL)))
    }

    // --- rule 3: overlapsAny ---

    @Test
    fun `overlap is detected for crossing ships`() {
        assertTrue(validation.overlapsAny(listOf(ship(2, 0, 0, HORIZONTAL)), ship(2, 1, 0, VERTICAL)))
    }

    @Test
    fun `overlap is detected for identical ships and at the last cell only`() {
        assertTrue(validation.overlapsAny(listOf(ship(3, 0, 0)), ship(3, 0, 0)))
        assertTrue(validation.overlapsAny(listOf(ship(3, 0, 0)), ship(2, 2, 0)))
    }

    @Test
    fun `overlap is checked against every accepted ship`() {
        val accepted = listOf(ship(2, 0, 0), ship(2, 5, 5))
        assertTrue(validation.overlapsAny(accepted, ship(2, 5, 5, VERTICAL)))
    }

    @Test
    fun `no overlap with an empty fleet or with distant, adjacent or diagonal ships`() {
        assertFalse(validation.overlapsAny(emptyList(), ship(2, 0, 0)))
        assertFalse(validation.overlapsAny(listOf(ship(2, 0, 0)), ship(2, 5, 5)))
        assertFalse(validation.overlapsAny(listOf(ship(2, 0, 0)), ship(2, 2, 0)))
        assertFalse(validation.overlapsAny(listOf(ship(2, 0, 0)), ship(2, 2, 1)))
    }

    // --- rule 4: sharesEdgeWithAny ---

    @Test
    fun `corner touch does not share an edge`() {
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 2, 1)))
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 2, 1, VERTICAL)))
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(2, 2, 2)), ship(2, 0, 1)))
    }

    @Test
    fun `sample log corner touch of two size 4 ships does not share an edge`() {
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(4, 0, 6)), ship(4, 4, 5)))
    }

    @Test
    fun `end to end ships share an edge`() {
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 2, 0)))
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0, VERTICAL)), ship(2, 0, 2, VERTICAL)))
    }

    @Test
    fun `side by side ships share an edge`() {
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 0, 1)))
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 1, 1)))
    }

    @Test
    fun `perpendicular ship touching a side shares an edge`() {
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(3, 2, 2, HORIZONTAL)), ship(2, 3, 3, VERTICAL)))
    }

    @Test
    fun `edge sharing is checked against every accepted ship and an empty fleet has none`() {
        assertFalse(validation.sharesEdgeWithAny(emptyList(), ship(2, 0, 0)))
        assertTrue(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0), ship(2, 7, 7)), ship(2, 7, 8)))
    }

    @Test
    fun `ships with a one-cell gap do not share an edge`() {
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 3, 0)))
        assertFalse(validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), ship(2, 0, 2)))
    }

    // --- validatePlacement: spec 3.2 table ---

    @Test
    fun `spec table corner touch is valid`() {
        assertTrue(PlacementValidation(twos).validatePlacement(listOf(ship(2, 0, 0)), ship(2, 2, 1)))
    }

    @Test
    fun `spec table end to end is invalid`() {
        assertFalse(PlacementValidation(twos).validatePlacement(listOf(ship(2, 0, 0)), ship(2, 2, 0)))
    }

    @Test
    fun `spec table side by side is invalid`() {
        assertFalse(PlacementValidation(twos).validatePlacement(listOf(ship(2, 0, 0)), ship(2, 0, 1)))
    }

    @Test
    fun `spec table overlap is invalid`() {
        assertFalse(PlacementValidation(twos).validatePlacement(listOf(ship(2, 0, 0)), ship(2, 1, 0, VERTICAL)))
    }

    @Test
    fun `first ship of a valid size on the board is valid`() {
        assertTrue(PlacementValidation(default).validatePlacement(emptyList(), ship(5, 5, 0)))
        assertTrue(PlacementValidation(default).validatePlacement(emptyList(), ship(4, 0, 6, VERTICAL)))
    }

    @Test
    fun `validatePlacement rejects a ship off the board`() {
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(5, 6, 0)))
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(4, 0, 7, VERTICAL)))
        assertFalse(PlacementValidation(small).validatePlacement(emptyList(), ship(5, 0, 0, VERTICAL)))
    }

    @Test
    fun `validatePlacement accepts on a 6x4 board a ship at the right and bottom edges`() {
        assertTrue(PlacementValidation(small).validatePlacement(emptyList(), ship(5, 1, 0)))
        assertTrue(PlacementValidation(small).validatePlacement(emptyList(), ship(4, 5, 0, VERTICAL)))
    }

    @Test
    fun `validatePlacement rejects a size that is not remaining`() {
        val accepted = listOf(ship(5, 0, 0))
        assertFalse(PlacementValidation(default).validatePlacement(accepted, ship(5, 0, 2)))
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(1, 0, 0)))
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(6, 0, 0)))
    }

    @Test
    fun `validatePlacement rejects an exhausted size even when geometry is fine`() {
        val accepted = listOf(ship(4, 0, 0), ship(4, 0, 2))
        assertFalse(PlacementValidation(default).validatePlacement(accepted, ship(4, 0, 4)))
        assertTrue(PlacementValidation(default).validatePlacement(accepted, ship(3, 0, 4)))
    }

    @Test
    fun `validatePlacement rejects a non-positive size without throwing`() {
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(0, 0, 0)))
        assertFalse(PlacementValidation(default).validatePlacement(emptyList(), ship(-1, 0, 0)))
    }

    @Test
    fun `rule helpers do not throw for a non-positive size`() {
        val invalid = ship(-1, 0, 0)

        validation.fitsOnBoard(invalid)
        validation.overlapsAny(listOf(ship(2, 0, 0)), invalid)
        validation.sharesEdgeWithAny(listOf(ship(2, 0, 0)), invalid)
    }
}
