package jd.mg.ships.engine

/** Receives the events of one [Game] synchronously, in the order the facts are decided (ADR 0004). */
internal fun interface GameListener {
    fun onEvent(event: GameEvent)
}
