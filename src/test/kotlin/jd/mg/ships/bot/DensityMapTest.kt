package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Densities counted by hand on small boards, from spec 3.2 and 5 (ADR 0006). These tests pin what the density keeps and
 * where it counts; `DensitySoundnessTest` pins that it never drops a true ship.
 */
class DensityMapTest {
    private fun densityMap(knowledge: ShotKnowledge): Map<Position, Int> = DensityMap().countMap(knowledge)

    /** A row of counts at `y = 0`, left to right; a count of 0 is absent from the map, like in the density. */
    private fun rowMap(vararg countList: Int, y: Int = 0): Map<Position, Int> =
        countList.withIndex().filter { it.value > 0 }.associate { Position(it.index, y) to it.value }

    private fun horizontal(size: Int, x: Int, y: Int = 0) = ShipPlacement(size, Position(x, y), Direction.HORIZONTAL)

    @Test
    fun `the middle of a gap has the highest density`() {
        val board = BotBoard(width = 5, height = 1)

        assertEquals(rowMap(1, 2, 3, 2, 1), densityMap(ShotKnowledge(board, listOf(3))))
    }

    @Test
    fun `vertical placements count as well, on a board that is not a single row`() {
        val board = BotBoard(width = 3, height = 2)
        val expectedMap: Map<Position, Int> = rowMap(2, 3, 2, y = 0) + rowMap(2, 3, 2, y = 1)

        // size 2: horizontal 1, 2, 1 in each row; vertical 1 in each column.
        assertEquals(expectedMap, densityMap(ShotKnowledge(board, listOf(2))))
    }

    @Test
    fun `a miss removes every placement through it`() {
        val board = BotBoard(width = 5, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2)).after(Shot(Position(2, 0), ShotResult.MISS))

        assertEquals(rowMap(1, 1, 0, 1, 1), densityMap(knowledge))
    }

    @Test
    fun `two ships of one size weigh twice as much as one`() {
        val board = BotBoard(width = 3, height = 1)

        assertEquals(rowMap(2, 4, 2), densityMap(ShotKnowledge(board, listOf(2, 2))))
    }

    @Test
    fun `a ship of size 1 is counted once per cell`() {
        val board = BotBoard(width = 3, height = 1)

        assertEquals(rowMap(1, 1, 1), densityMap(ShotKnowledge(board, listOf(1))))
    }

    @Test
    fun `a sunk ship and its edge neighbours leave no placement`() {
        val board = BotBoard(width = 6, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 2))
            .after(Shot(Position(1, 0), ShotResult.HIT))
            .after(Shot(Position(2, 0), ShotResult.SUNK, horizontal(2, 1)))

        assertEquals(rowMap(0, 0, 0, 0, 1, 1), densityMap(knowledge))
    }

    @Test
    fun `the diagonal cells of a sunk ship still count`() {
        val board = BotBoard(width = 4, height = 3)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 1))
            .after(Shot(Position(1, 1), ShotResult.HIT))
            .after(Shot(Position(2, 1), ShotResult.SUNK, horizontal(2, 1, 1)))
        val cornerMap: Map<Position, Int> =
            listOf(Position(0, 0), Position(3, 0), Position(0, 2), Position(3, 2)).associateWith { 1 }

        assertEquals(cornerMap, densityMap(knowledge))
    }

    @Test
    fun `a hit diagonal to a sunk ship is a ship of size 1, and the neighbour cells of the sunk ship stay empty`() {
        val board = BotBoard(width = 4, height = 3)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 2, 1))
            .after(Shot(Position(1, 1), ShotResult.HIT))
            .after(Shot(Position(2, 1), ShotResult.SUNK, horizontal(2, 1, 1)))
            .after(Shot(Position(0, 0), ShotResult.HIT))
        val cornerMap: Map<Position, Int> =
            listOf(Position(0, 0), Position(3, 0), Position(0, 2), Position(3, 2)).associateWith { 1 }

        // (0,0) cannot extend to (1,0) or (0,1), the neighbours of the sunk ship, so no placement of size 2 is left.
        assertEquals(cornerMap, densityMap(knowledge))
    }

    @Test
    fun `a placement beside an uncovered hit is dropped, one covering it is kept`() {
        val board = BotBoard(width = 5, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2)).after(Shot(Position(2, 0), ShotResult.HIT))

        // (0,0)-(1,0) and (3,0)-(4,0) touch the hit by an edge; (1,0)-(2,0) and (2,0)-(3,0) cover it.
        assertEquals(rowMap(0, 1, 2, 1, 0), densityMap(knowledge))
    }

    @Test
    fun `two adjacent hits belong to one ship, so only placements that cover both are left`() {
        val board = BotBoard(width = 8, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3))
            .after(Shot(Position(3, 0), ShotResult.HIT))
            .after(Shot(Position(4, 0), ShotResult.HIT))

        assertEquals(rowMap(0, 0, 1, 2, 2, 1, 0, 0), densityMap(knowledge))
    }

    @Test
    fun `two adjacent hits fix the axis, so the cells beside the ship are empty (spec 5)`() {
        val board = BotBoard()
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3))
            .after(Shot(Position(6, 5), ShotResult.HIT))
            .after(Shot(Position(7, 5), ShotResult.HIT))
        val cellMap: Map<Position, Int> = densityMap(knowledge)
        val besideSet: Set<Position> = setOf(Position(6, 4), Position(7, 4), Position(6, 6), Position(7, 6))

        assertTrue(besideSet.none { it in cellMap })
        assertTrue(listOf(Position(5, 5), Position(6, 5), Position(7, 5), Position(8, 5)).all { it in cellMap })
    }

    @Test
    fun `two diagonal hits of two ships keep both true ships and drop the placements that touch the other hit`() {
        val board = BotBoard(width = 8, height = 8)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 2))
            .after(Shot(Position(3, 3), ShotResult.HIT))
            .after(Shot(Position(4, 4), ShotResult.HIT))
        val density = DensityMap()
        val cellMap: Map<Position, Int> = density.countMap(knowledge)

        assertTrue(density.isPossible(horizontal(2, 2, 3), knowledge))
        assertTrue(density.isPossible(horizontal(2, 4, 4), knowledge))
        assertFalse(density.isPossible(horizontal(2, 3, 3), knowledge))
        assertFalse(density.isPossible(ShipPlacement(2, Position(3, 3), Direction.VERTICAL), knowledge))
        assertTrue(Position(4, 3) !in cellMap)
        assertTrue(Position(3, 4) !in cellMap)
    }

    @Test
    fun `no ship left means no density`() {
        val board = BotBoard(width = 3, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(1))
            .after(Shot(Position(1, 0), ShotResult.SUNK, horizontal(1, 1)))

        assertEquals(emptyMap(), densityMap(knowledge))
    }

    @Test
    fun `a placement that leaves the board is not possible`() {
        val knowledge = ShotKnowledge(BotBoard(width = 5, height = 1), listOf(2))
        val density = DensityMap()

        assertFalse(density.isPossible(horizontal(2, 4), knowledge))
        assertFalse(density.isPossible(horizontal(2, -1), knowledge))
        assertFalse(density.isPossible(ShipPlacement(2, Position(0, 0), Direction.VERTICAL), knowledge))
        assertTrue(density.isPossible(horizontal(2, 3), knowledge))
    }

    @Test
    fun `isPossible follows the same rules for one placement`() {
        val board = BotBoard(width = 5, height = 1)
        val density = DensityMap()
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2))
            .after(Shot(Position(2, 0), ShotResult.HIT))
            .after(Shot(Position(4, 0), ShotResult.MISS))

        assertFalse(density.isPossible(horizontal(2, 0), knowledge))
        assertTrue(density.isPossible(horizontal(2, 1), knowledge))
        assertTrue(density.isPossible(horizontal(2, 2), knowledge))
        assertFalse(density.isPossible(horizontal(2, 3), knowledge))
    }

    private fun targetMap(knowledge: ShotKnowledge): Map<Position, Int> = DensityMap().targetCountMap(knowledge)

    @Test
    fun `target density without an unsunk hit is empty`() {
        val board = BotBoard(width = 5, height = 1)

        assertEquals(emptyMap(), targetMap(ShotKnowledge(board, listOf(2))))
        assertEquals(
            emptyMap(),
            targetMap(ShotKnowledge(board, listOf(2)).after(Shot(Position(2, 0), ShotResult.MISS))),
        )
    }

    @Test
    fun `target density counts only the placements that cover the hit`() {
        val board = BotBoard(width = 8, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3)).after(Shot(Position(0, 0), ShotResult.HIT))

        // Hunt would count 1, 1, 2, 2, 3, 3, 2, 1; only the placement 0-2 covers the hit.
        assertEquals(rowMap(1, 1, 1), targetMap(knowledge))
    }

    @Test
    fun `target density of a hit in the middle of a gap is highest at the hit and falls off on both sides`() {
        val board = BotBoard(width = 6, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 3)).after(Shot(Position(2, 0), ShotResult.HIT))

        // size 2: placements 1-2, 2-3; size 3: placements 0-2, 1-3, 2-4.
        assertEquals(rowMap(1, 3, 5, 3, 1), targetMap(knowledge))
    }

    @Test
    fun `target density keeps the weight of ships of one size`() {
        val board = BotBoard(width = 5, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 2)).after(Shot(Position(0, 0), ShotResult.HIT))

        assertEquals(rowMap(2, 2), targetMap(knowledge))
    }

    @Test
    fun `target density of two adjacent hits leaves out the placements far from them`() {
        val board = BotBoard(width = 9, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3))
            .after(Shot(Position(3, 0), ShotResult.HIT))
            .after(Shot(Position(4, 0), ShotResult.HIT))

        // Hunt also counts the placement 6-8, which touches no hit.
        assertEquals(rowMap(0, 0, 1, 2, 2, 1), targetMap(knowledge))
    }

    @Test
    fun `target density of two hits with a gap between them counts the placements that cover one of them`() {
        val board = BotBoard(width = 7, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3))
            .after(Shot(Position(1, 0), ShotResult.HIT))
            .after(Shot(Position(3, 0), ShotResult.HIT))

        // 1-3 covers both; 3-5 covers one and touches the other by no edge; 0-2 and 2-4 touch an uncovered hit.
        assertEquals(rowMap(0, 1, 1, 2, 1, 1), targetMap(knowledge))
    }

    @Test
    fun `target density of a hit beside a miss has only the placements on the other side`() {
        val board = BotBoard(width = 7, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2))
            .after(Shot(Position(2, 0), ShotResult.HIT))
            .after(Shot(Position(3, 0), ShotResult.MISS))

        assertEquals(rowMap(0, 1, 1), targetMap(knowledge))
    }

    @Test
    fun `target density of a hit in a corner extends along both axes`() {
        val board = BotBoard(width = 4, height = 3)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2)).after(Shot(Position(0, 0), ShotResult.HIT))
        val expectedMap: Map<Position, Int> = mapOf(Position(0, 0) to 2, Position(1, 0) to 1, Position(0, 1) to 1)

        assertEquals(expectedMap, targetMap(knowledge))
    }

    @Test
    fun `target density leaves out the sunk ship and the neighbours of it, and follows the next unsunk hit`() {
        val board = BotBoard(width = 9, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2, 2))
            .after(Shot(Position(0, 0), ShotResult.HIT))
            .after(Shot(Position(1, 0), ShotResult.SUNK, horizontal(2, 0)))
            .after(Shot(Position(5, 0), ShotResult.HIT))

        // One ship of size 2 is left; the cells 0-2 are blocked; 4-5 and 5-6 cover the hit.
        assertEquals(rowMap(0, 0, 0, 0, 1, 2, 1), targetMap(knowledge))
    }

    @Test
    fun `target density is empty when no possible placement covers an unsunk hit`() {
        val board = BotBoard(width = 6, height = 1)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(2))
            .after(Shot(Position(0, 0), ShotResult.HIT))
            .after(Shot(Position(1, 0), ShotResult.MISS))

        // The only placement through the hit covers a miss, yet hunt still counts 2-3, 3-4 and 4-5.
        assertEquals(emptyMap(), targetMap(knowledge))
        assertEquals(rowMap(0, 0, 1, 2, 2, 1), densityMap(knowledge))
    }

    @Test
    fun `target density is a subset of hunt density, counted from the same placements`() {
        val board = BotBoard(width = 6, height = 4)
        val knowledge: ShotKnowledge = ShotKnowledge(board, listOf(3, 2, 2))
            .after(Shot(Position(2, 1), ShotResult.HIT))
            .after(Shot(Position(3, 1), ShotResult.HIT))
            .after(Shot(Position(0, 3), ShotResult.MISS))
        val huntMap: Map<Position, Int> = densityMap(knowledge)
        val targetCountMap: Map<Position, Int> = targetMap(knowledge)

        assertTrue(targetCountMap.isNotEmpty())
        assertTrue(targetCountMap.all { (cell, count) -> count <= (huntMap[cell] ?: 0) })
    }
}
