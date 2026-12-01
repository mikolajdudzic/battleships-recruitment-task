package jd.mg.ships.rules

/** The two players of a game. */
internal enum class PlayerId {
    PLAYER_1,
    PLAYER_2,
    ;

    /** The other player. After every valid shot the turn passes to the opponent (spec 4, rule 4). */
    val opponent: PlayerId
        get() = when (this) {
            PLAYER_1 -> PLAYER_2
            PLAYER_2 -> PLAYER_1
        }
}
