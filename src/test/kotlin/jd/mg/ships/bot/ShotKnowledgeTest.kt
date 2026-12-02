package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the bot may deduce from its own shots: spec 4.2 and the table of spec 5. */
class ShotKnowledgeTest {
    private val board = BotBoard(width = 4, height = 3)
    private val fresh = ShotKnowledge(board, fleet = listOf(2, 2, 1))
    private val sunkShip = ShipPlacement(2, Position(1, 1), Direction.HORIZONTAL)

    private fun sinkInMiddle(start: ShotKnowledge): ShotKnowledge =
        start.after(Shot(Position(1, 1), ShotResult.HIT)).after(Shot(Position(2, 1), ShotResult.SUNK, sunkShip))

    @Test
    fun `nothing is known before the first shot`() {
        assertEquals(listOf(2, 2, 1), fresh.remainingSizeList)
        assertEquals(emptySet(), fresh.blockedCellSet)
        assertEquals(emptySet(), fresh.unsunkHitSet)
        assertEquals(emptySet(), fresh.sunkCellSet)
    }

    @Test
    fun `a miss blocks its cell and nothing else`() {
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(1, 1), ShotResult.MISS))

        assertEquals(setOf(Position(1, 1)), knowledge.blockedCellSet)
        assertEquals(setOf(Position(1, 1)), knowledge.missSet)
        assertEquals(emptySet(), knowledge.unsunkHitSet)
    }

    @Test
    fun `a hit is an unsunk hit and blocks nothing`() {
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(1, 1), ShotResult.HIT))

        assertEquals(setOf(Position(1, 1)), knowledge.unsunkHitSet)
        assertEquals(emptySet(), knowledge.blockedCellSet)
        assertEquals(listOf(2, 2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `a sunk ship and its edge neighbours are blocked and the ship size leaves the fleet`() {
        val knowledge: ShotKnowledge = sinkInMiddle(fresh)
        val edgeNeighbourSet: Set<Position> = setOf(
            Position(0, 1),
            Position(3, 1),
            Position(1, 0),
            Position(2, 0),
            Position(1, 2),
            Position(2, 2),
        )

        assertEquals(setOf(Position(1, 1), Position(2, 1)), knowledge.sunkCellSet)
        assertEquals(setOf(Position(1, 1), Position(2, 1)) + edgeNeighbourSet, knowledge.blockedCellSet)
        assertEquals(listOf(2, 1), knowledge.remainingSizeList)
        assertEquals(emptySet(), knowledge.unsunkHitSet)
    }

    @Test
    fun `the diagonal cells of a sunk ship are not blocked`() {
        val knowledge: ShotKnowledge = sinkInMiddle(fresh)
        val diagonalSet: Set<Position> = setOf(Position(0, 0), Position(3, 0), Position(0, 2), Position(3, 2))

        assertTrue(diagonalSet.none { it in knowledge.blockedCellSet })
    }

    @Test
    fun `a hit of another ship stays unsunk when one ship is sunk`() {
        val knowledge: ShotKnowledge = sinkInMiddle(fresh).after(Shot(Position(0, 0), ShotResult.HIT))

        assertEquals(setOf(Position(0, 0)), knowledge.unsunkHitSet)
    }

    @Test
    fun `a sunk shot without the ship is a hit and does not throw`() {
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(1, 1), ShotResult.SUNK))

        assertEquals(setOf(Position(1, 1)), knowledge.unsunkHitSet)
        assertEquals(listOf(2, 2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `two sunk ships remove two sizes and a repeated hit changes nothing`() {
        val knowledge: ShotKnowledge = fresh
            .after(Shot(Position(0, 0), ShotResult.SUNK, ShipPlacement(1, Position(0, 0), Direction.HORIZONTAL)))
            .after(Shot(Position(1, 1), ShotResult.HIT))
            .after(Shot(Position(1, 1), ShotResult.HIT))
            .after(Shot(Position(2, 1), ShotResult.SUNK, sunkShip))

        assertEquals(listOf(2), knowledge.remainingSizeList)
        assertEquals(setOf(Position(0, 0), Position(1, 1), Position(2, 1)), knowledge.sunkCellSet)
        assertEquals(emptySet(), knowledge.unsunkHitSet)
    }

    @Test
    fun `a sunk ship whose size is not in the fleet does not break anything`() {
        val odd = ShipPlacement(9, Position(0, 0), Direction.HORIZONTAL)
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(0, 0), ShotResult.SUNK, odd))

        assertEquals(listOf(2, 2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `a sunk ship that does not lie on the board is taken as a hit only`() {
        val huge = ShipPlacement(HUGE_SIZE, Position(0, 0), Direction.HORIZONTAL)
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(0, 0), ShotResult.SUNK, huge))

        assertEquals(emptyList(), knowledge.sunkShipList)
        assertEquals(setOf(Position(0, 0)), knowledge.unsunkHitSet)
        assertEquals(listOf(2, 2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `a sunk ship that does not contain the shot is taken as a hit only`() {
        val elsewhere = ShipPlacement(2, Position(0, 2), Direction.HORIZONTAL)
        val knowledge: ShotKnowledge = fresh.after(Shot(Position(3, 0), ShotResult.SUNK, elsewhere))

        assertEquals(emptyList(), knowledge.sunkShipList)
        assertEquals(setOf(Position(3, 0)), knowledge.unsunkHitSet)
        assertEquals(listOf(2, 2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `the same ship reported sunk twice leaves the fleet once`() {
        val knowledge: ShotKnowledge = sinkInMiddle(fresh).after(Shot(Position(1, 1), ShotResult.SUNK, sunkShip))

        assertEquals(listOf(sunkShip), knowledge.sunkShipList)
        assertEquals(listOf(2, 1), knowledge.remainingSizeList)
    }

    @Test
    fun `the earlier state is not changed by a shot`() {
        fresh.after(Shot(Position(1, 1), ShotResult.MISS))

        assertEquals(emptySet(), fresh.missSet)
    }

    private companion object {
        const val HUGE_SIZE = 1_000_000
    }
}
