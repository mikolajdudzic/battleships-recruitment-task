package jd.mg.ships

import java.nio.file.Path
import kotlin.system.exitProcess

/** `./gradlew run`: plays one match, writes the log to the working directory, exits with [MatchRunner]'s code. */
fun main() {
    exitProcess(MatchRunner(Path.of("").toAbsolutePath()).run())
}
