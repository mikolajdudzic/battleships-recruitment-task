package jd.mg.ships.engine

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/*
 * The outcomes of one guarded `Player` call (ADR 0004). Only the bot guard decides which case applies;
 * `Game` checks every `ShipChosen` and `ShotChosen` against the rules (spec 6).
 * Each call has its own answer type, so a ship can never be given as a shot. `Failed` and `TimedOut`
 * can happen in any call, so one object serves all three types.
 */

/** The answer to `chooseShip`: [ShipChosen], [Failed] or [TimedOut]. */
internal sealed interface ShipAnswer

/** The answer to `chooseShot`: [ShotChosen], [Failed] or [TimedOut]. */
internal sealed interface ShotAnswer

/** The answer to `onShotResult`: [Done], [Failed] or [TimedOut]. */
internal sealed interface ReportAnswer

/** `chooseShip` returned [placement] within `moveTimeLimit`. It is not yet checked against the rules. */
internal data class ShipChosen(val placement: ShipPlacement) : ShipAnswer

/** `chooseShot` returned [position] within `moveTimeLimit`. It is not yet checked against the rules. */
internal data class ShotChosen(val position: Position) : ShotAnswer

/** `onShotResult` returned within `moveTimeLimit`. */
internal data object Done : ReportAnswer

/** The call threw or returned `null`: an invalid move for `chooseShip` and `chooseShot` (spec 6). */
internal data object Failed : ShipAnswer, ShotAnswer, ReportAnswer

/** The call took longer than `moveTimeLimit` or never returned: a loss at once (spec 6). */
internal data object TimedOut : ShipAnswer, ShotAnswer, ReportAnswer
