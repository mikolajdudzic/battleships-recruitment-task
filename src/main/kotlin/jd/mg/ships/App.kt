package jd.mg.ships

import java.nio.file.Path
import kotlin.system.exitProcess

/** `./gradlew run`: plays one match, writes the log to the working directory and exits (plan step 6, D8). */
fun main() {
    exitProcess(MatchRunner(Path.of("").toAbsolutePath()).run())
}
