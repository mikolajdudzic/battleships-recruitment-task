package jd.mg.ships.log

/** What a log validator found wrong (spec 8.1). */
internal enum class ProblemKind {
    /** A line breaks the grammar of spec 8 (8.1 does not list it; nothing else can be checked then). */
    SYNTAX,

    /** 8.1.1: the line types are not in the order place-ship, shots, one game-over, enemy-ship. */
    ORDER,

    /** 8.1.1: a time stamp is earlier than the one before it. */
    TIME_DECREASES,

    /** 8.1.2: a ship is not valid by spec 3.2, ship by ship, in the order of the log. */
    INVALID_PLACEMENT,

    /**
     * 8.1.2: outside a forfeit during placement (an incomplete fleet and no shot lines), the ship lines of a player
     * are not the configured fleet as a multiset of sizes (a problem of the whole file); after such a forfeit with
     * player 1's fleet incomplete, an `enemy-ship` line (at the first one).
     */
    FLEET_MISMATCH,

    /** 8.1.3: the shots do not alternate strictly. */
    NOT_ALTERNATING,

    /** 8.1.3: a shot is off the board or repeats an earlier shot of the same player. */
    INVALID_SHOT,

    /** 8.1.3: replaying the shot gives another `miss` / `hit` / `sunk ship-size=n` than the line says. */
    WRONG_SHOT_RESULT,

    /** 8.1.3: a shot follows the sink of a whole fleet. */
    SHOT_AFTER_FINAL_SINK,

    /** 8.1.4: `total-shots` or `enemy-total-shots` is not the number of shot lines. */
    SHOT_COUNT_MISMATCH,

    /** 8.1.5: the result disagrees with the replay (or with a forfeit during placement). */
    RESULT_MISMATCH,
}

/** One finding of [GameLogValidator]; [lineNumber] counts from 1 and is null for a defect of the whole file. */
internal data class LogProblem(val lineNumber: Int?, val kind: ProblemKind, val message: String)
