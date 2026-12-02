package jd.mg.ships.log

import java.nio.file.Path

/** Writes a finished log to [directory] (spec 8, D7, D8). */
@Suppress("UnusedPrivateProperty", "UnusedParameter") // skeleton: used by the logic commit
internal class GameLogFileWriter(private val directory: Path) {
    /**
     * Writes `recorder.text()` once to `ships-game-yyyyMMdd-HHmmss.log`, named from `recorder.firstInstant`
     * in `recorder.zone`, and returns the path. An existing file of that name is never overwritten:
     * `java.nio.file.FileAlreadyExistsException` is thrown (D8).
     */
    fun write(recorder: GameLogRecorder): Path = TODO()
}
