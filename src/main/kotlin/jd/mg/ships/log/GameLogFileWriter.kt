package jd.mg.ships.log

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/** Writes a finished log to [directory] (spec 8, D7, D8). */
internal class GameLogFileWriter(private val directory: Path) {
    /**
     * Writes `recorder.text()` once to `ships-game-yyyyMMdd-HHmmss.log`, named from `recorder.firstInstant`
     * in `recorder.zone`, and returns the path. An existing file of that name is never overwritten:
     * `java.nio.file.FileAlreadyExistsException` is thrown (D8).
     * [directory] must exist; it is not created. A write that fails half way (full disk) can leave a partial file,
     * and the next attempt then finds the name taken.
     */
    fun write(recorder: GameLogRecorder): Path {
        val firstInstant = checkNotNull(recorder.firstInstant) { "nothing to write: the log has no lines" }
        val path: Path = directory.resolve(LogFormat.fileName(firstInstant, recorder.zone))

        return Files.writeString(path, recorder.text(), StandardOpenOption.CREATE_NEW)
    }
}
