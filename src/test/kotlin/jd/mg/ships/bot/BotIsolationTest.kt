package jd.mg.ships.bot

import java.nio.file.Files
import java.nio.file.Path
import java.util.stream.Stream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * ADR 0003: the bot package depends only on the contract and the stdlib, so its files can be copied into the
 * organiser's engine; the rules core depends only on the contract, the stdlib and itself.
 */
class BotIsolationTest {
    private val sourceRoot: Path = Path.of("src/main/kotlin/jd/mg/ships")

    private fun fileList(directory: String): List<Path> =
        Files.walk(sourceRoot.resolve(directory)).use(::kotlinFileList)

    private fun kotlinFileList(stream: Stream<Path>): List<Path> = stream.filter(::isKotlinFile).toList()

    private fun isKotlinFile(path: Path): Boolean = path.toString().endsWith(".kt")

    private fun problemMap(directory: String, ownPackage: String): Map<String, List<String>> =
        fileList(directory).associate { it.toString() to ImportScan.problemList(Files.readString(it), ownPackage) }
            .filterValues { it.isNotEmpty() }

    @Test
    fun `the bot package has files and none imports the engine, the rules or the JDK`() {
        assertTrue(fileList("bot").isNotEmpty())
        assertEquals(emptyMap(), problemMap("bot", "jd.mg.ships.bot"))
    }

    @Test
    fun `the rules core has files and imports only the contract, the stdlib and itself`() {
        assertTrue(fileList("rules").isNotEmpty())
        assertEquals(emptyMap(), problemMap("rules", "jd.mg.ships.rules"))
    }

    @Test
    fun `the scan reports the problems it is meant to find`() {
        val own = "jd.mg.ships.bot"
        val badImport = "package $own\n\nimport jd.mg.ships.rules.Geometry\n"
        val jdkImport = "package $own\n\nimport java.util.Random\n"
        val jdkInline = "package $own\n\nval random = java.util.Random()\n"
        val fullName = "package $own\n\nval x = jd.mg.ships.engine.Game\n"
        val prefixOfOwn = "package $own\n\nval x = jd.mg.ships.b.Thing\n"
        val wrongPackage = "package jd.mg.ships.other\n"

        assertEquals(listOf("jd.mg.ships.rules.Geometry", "jd.mg.ships.rules"), ImportScan.problemList(badImport, own))
        assertTrue(ImportScan.problemList(jdkImport, own).isNotEmpty())
        assertTrue(ImportScan.problemList(jdkInline, own).isNotEmpty())
        assertTrue(ImportScan.problemList(fullName, own).isNotEmpty())
        assertTrue(ImportScan.problemList(prefixOfOwn, own).isNotEmpty())
        assertTrue(ImportScan.problemList(wrongPackage, own).isNotEmpty())
    }

    @Test
    fun `the scan accepts the contract, the stdlib, the own package and a file with CRLF line ends`() {
        val own = "jd.mg.ships.bot"
        val fine = "package $own\r\n\r\nimport kotlin.random.Random\r\nimport jd.mg.ships.tournament.api.Bot\r\n"

        assertEquals(emptyList(), ImportScan.problemList(fine, own))
    }
}
