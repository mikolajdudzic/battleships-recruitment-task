package jd.mg.ships.log

import jd.mg.ships.engine.GameEvent
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult.MISS
import org.junit.jupiter.api.io.TempDir
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GameLogFileWriterTest {
    @TempDir
    lateinit var directory: Path

    private val clock = SettableClock(SAMPLE_START, PLUS_TWO)
    private val recorder = GameLogRecorder(clock)

    private fun recordSmallLog() {
        recorder.onEvent(GameEvent.ShipPlaced(PLAYER_1, ShipPlacement(5, Position(9, 3), VERTICAL)))
        clock.now = SAMPLE_START.plusMillis(10)
        recorder.onEvent(GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
    }

    private fun readText(path: Path): String = String(Files.readAllBytes(path), Charsets.UTF_8)

    @Test
    fun `writes exactly the text of the recorder`() {
        recordSmallLog()

        val path: Path = GameLogFileWriter(directory).write(recorder)

        assertEquals(recorder.text(), readText(path))
        assertEquals(
            "19:59:48.680 place-ship: size=5 pos=(9,3) dir=vertical\n19:59:48.690 shot: pos=(0,2) result=miss\n",
            readText(path),
        )
    }

    @Test
    fun `names the file from the first instant in the zone of the recorder`() {
        recordSmallLog()

        val path: Path = GameLogFileWriter(directory).write(recorder)

        assertEquals("ships-game-20261119-195948.log", path.fileName.toString())
    }

    @Test
    fun `the zone of the clock decides the name, not the zone of the machine`() {
        val utcClock = SettableClock(SAMPLE_START, ZoneOffset.UTC)
        val utcRecorder = GameLogRecorder(utcClock)

        utcRecorder.onEvent(GameEvent.ShipPlaced(PLAYER_1, ShipPlacement(5, Position(9, 3), VERTICAL)))
        val path: Path = GameLogFileWriter(directory).write(utcRecorder)

        assertEquals("ships-game-20261119-175948.log", path.fileName.toString())
    }

    @Test
    fun `the file is in the given directory and the returned path points to it`() {
        recordSmallLog()

        val path: Path = GameLogFileWriter(directory).write(recorder)

        assertEquals(directory, path.parent)
        assertTrue(Files.isRegularFile(path))
        assertEquals(
            listOf(path.fileName.toString()),
            Files.list(directory).use { stream ->
                stream.map { it.fileName.toString() }.toList()
            },
        )
    }

    @Test
    fun `an existing file of the same name is not overwritten`() {
        recordSmallLog()
        val existing: Path = directory.resolve("ships-game-20261119-195948.log")

        Files.writeString(existing, "earlier game\n")

        assertFailsWith<FileAlreadyExistsException> { GameLogFileWriter(directory).write(recorder) }
        assertEquals("earlier game\n", readText(existing))
    }

    @Test
    fun `writing the same recorder a second time fails the same way and keeps the first file`() {
        recordSmallLog()
        val writer = GameLogFileWriter(directory)
        val path: Path = writer.write(recorder)
        val firstContent: String = readText(path)

        assertFailsWith<FileAlreadyExistsException> { writer.write(recorder) }
        assertEquals(firstContent, readText(path))
    }
}
