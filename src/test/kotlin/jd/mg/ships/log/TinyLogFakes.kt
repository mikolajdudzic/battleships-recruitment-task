package jd.mg.ships.log

/**
 * A game on [TINY] (5 x 3, fleet [2]) that stops after [shotEventList], written by hand. Player 1's ship is
 * (0,0) horizontal, player 2's ship is (3,2) horizontal. Both counts of `game-over` are the number of `shot` and
 * `enemy-shot` lines in [shotEventList]. Unless the replay sinks a whole fleet any [result] is valid (a forfeit);
 * when it does, pass the matching [result].
 */
internal fun tinyLog(vararg shotEvent: String, result: String = "loss"): String {
    val shotCount: Int = shotEvent.count { it.startsWith("shot:") }
    val enemyShotCount: Int = shotEvent.count { it.startsWith("enemy-shot:") }
    val gameOver = "game-over: result=$result total-shots=$shotCount enemy-total-shots=$enemyShotCount"
    val eventList: List<String> = listOf("place-ship: size=2 pos=(0,0) dir=horizontal") +
        shotEvent.toList() +
        gameOver +
        "enemy-ship: size=2 pos=(3,2) dir=horizontal"

    return logOf(eventList)
}
