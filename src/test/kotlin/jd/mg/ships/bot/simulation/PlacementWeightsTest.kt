package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals

/** The weights of ADR 0006 on a 10 x 10 board: what each rule says about a candidate ship. */
class PlacementWeightsTest {
    private val config: RulesConfig = RulesConfig.DEFAULT

    private fun ship(size: Int, x: Int, y: Int, direction: Direction) = ShipPlacement(size, Position(x, y), direction)

    private fun PlacementWeight.of(
        ship: ShipPlacement,
        accepted: List<ShipPlacement> = emptyList(),
        on: RulesConfig = config,
    ): Double = weight(on, accepted, ship)

    @Test
    fun `vertical weighs a vertical ship by the factor and a horizontal one by 1`() {
        val rule: PlacementWeight = PlacementWeights.vertical(3.0)

        assertEquals(3.0, rule.of(ship(3, 2, 2, Direction.VERTICAL)))
        assertEquals(1.0, rule.of(ship(3, 2, 2, Direction.HORIZONTAL)))
    }

    @Test
    fun `vertical leaves a ship of one cell neutral, as it has no direction`() {
        assertEquals(1.0, PlacementWeights.vertical(3.0).of(ship(1, 2, 2, Direction.HORIZONTAL)))
        assertEquals(1.0, PlacementWeights.vertical(3.0).of(ship(1, 2, 2, Direction.VERTICAL)))
    }

    @Test
    fun `columns weighs a ship by the factor to the number of its cells in the first, middle and last column`() {
        val rule: PlacementWeight = PlacementWeights.columns(0.5)

        assertEquals(1.0, rule.of(ship(2, 1, 1, Direction.HORIZONTAL)), "columns 2 and 3 (x = 1, 2)")
        assertEquals(0.5, rule.of(ship(2, 0, 1, Direction.HORIZONTAL)), "the first column (x = 0) and x = 1")
        assertEquals(0.5, rule.of(ship(2, 3, 1, Direction.HORIZONTAL)), "x = 3 and the middle column (x = 4)")
        assertEquals(0.5, rule.of(ship(2, 8, 1, Direction.HORIZONTAL)), "x = 8 and the last column (x = 9)")
        assertEquals(0.5, rule.of(ship(4, 3, 1, Direction.HORIZONTAL)), "x = 3, 4, 5, 6: one middle column")
        assertEquals(0.25, rule.of(ship(5, 0, 1, Direction.HORIZONTAL)), "x = 0..4: the first and the middle column")
    }

    @Test
    fun `columns are the first, the middle and the last column of the width, not fixed numbers`() {
        val rule: PlacementWeight = PlacementWeights.columns(0.5)
        val width7 = RulesConfig(boardWidth = 7, boardHeight = 7, fleet = listOf(2))
        val width8 = RulesConfig(boardWidth = 8, boardHeight = 8, fleet = listOf(2))

        assertEquals(0.5, rule.of(ship(1, 3, 0, Direction.HORIZONTAL), on = width7), "x = 3 is the middle of 7")
        assertEquals(0.5, rule.of(ship(1, 6, 0, Direction.HORIZONTAL), on = width7), "x = 6 is the last of 7")
        assertEquals(1.0, rule.of(ship(1, 4, 0, Direction.HORIZONTAL), on = width7), "x = 4 is not a column of 7")
        assertEquals(0.5, rule.of(ship(1, 3, 0, Direction.HORIZONTAL), on = width8), "x = 3 is the middle of 8")
        assertEquals(1.0, rule.of(ship(1, 4, 0, Direction.HORIZONTAL), on = width8), "x = 4 is not a column of 8")
    }

    @Test
    fun `columns counts a vertical ship in one column once per cell`() {
        val rule: PlacementWeight = PlacementWeights.columns(0.5)

        assertEquals(0.5 * 0.5 * 0.5, rule.of(ship(3, 9, 2, Direction.VERTICAL)))
        assertEquals(1.0, rule.of(ship(3, 2, 2, Direction.VERTICAL)))
    }

    @Test
    fun `grouped weighs a ship near an accepted ship by the factor, and the first ship by 1`() {
        val rule: PlacementWeight = PlacementWeights.grouped(3.0)
        val accepted: List<ShipPlacement> = listOf(ship(3, 2, 2, Direction.HORIZONTAL))

        assertEquals(1.0, rule.of(ship(2, 7, 7, Direction.HORIZONTAL)), "no ship accepted yet")
        assertEquals(3.0, rule.of(ship(2, 2, 4, Direction.HORIZONTAL), accepted), "one empty row between")
        assertEquals(3.0, rule.of(ship(2, 5, 3, Direction.VERTICAL), accepted), "a corner touch is fine and close")
        assertEquals(1.0, rule.of(ship(2, 2, 5, Direction.HORIZONTAL), accepted), "two empty rows between")
        assertEquals(1.0, rule.of(ship(2, 2, 6, Direction.HORIZONTAL), accepted), "far away")
    }

    @Test
    fun `grouped applies the factor once, however many ships are near`() {
        val rule: PlacementWeight = PlacementWeights.grouped(3.0)
        val accepted: List<ShipPlacement> = listOf(
            ship(2, 2, 2, Direction.HORIZONTAL),
            ship(2, 6, 2, Direction.HORIZONTAL),
        )

        assertEquals(3.0, rule.of(ship(2, 4, 4, Direction.HORIZONTAL), accepted), "near both accepted ships")
    }

    @Test
    fun `product multiplies the weights, and the empty product is neutral`() {
        val rule: PlacementWeight = PlacementWeights.product(
            listOf(PlacementWeights.vertical(3.0), PlacementWeights.columns(0.5)),
        )

        val verticalInLastColumn: ShipPlacement = ship(2, 9, 1, Direction.VERTICAL)

        assertEquals(3.0 * 0.5 * 0.5, rule.of(verticalInLastColumn), "vertical, two cells in the last column")
        assertEquals(1.0, PlacementWeights.product(emptyList()).of(ship(2, 1, 1, Direction.HORIZONTAL)))
    }
}
