package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class MapNameRuleTest {
    private val rule = MapNameRule()

    private fun lintNameList(code: String): List<String> = rule.lint(code.trimIndent()).reportedNameList()

    private fun lintLineList(code: String): List<Int> =
        rule.lint(code.trimIndent()).map { it.location.source.line }.sorted()

    @Test
    fun `declared Map and MutableMap with a wrong name are reported`() {
        val code =
            """
            class Game {
                val a: Map<Int, String> = emptyMap()
                val b: MutableMap<Int, String> = mutableMapOf()
            }
            val c: Map<Int, String> = emptyMap()
            """
        assertEquals(listOf("a", "b", "c"), lintNameList(code))
    }

    @Test
    fun `parameters with a wrong name are reported`() {
        val code =
            """
            fun place(a: Map<Int, String>, b: MutableMap<Int, String>) {}
            class Game(val c: Map<Int, String>)
            """
        assertEquals(listOf("a", "b", "c"), lintNameList(code))
    }

    @Test
    fun `local variable with a wrong name is reported`() {
        assertEquals(listOf("fleet"), lintNameList("""fun f() { val fleet: Map<Int, String> = emptyMap() }"""))
    }

    @Test
    fun `nullable Map with a wrong name is reported`() {
        assertEquals(listOf("fleet"), lintNameList("""fun f() { val fleet: Map<Int, String>? = null }"""))
    }

    @Test
    fun `nullable Map with a Map suffix is not reported`() {
        val code =
            """
            fun f(fleetMap: Map<Int, String>?) {
                val otherMap: Map<Int, String>? = null
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `qualified kotlin collections Map is reported`() {
        assertEquals(listOf("fleet"), lintNameList("""fun f(fleet: kotlin.collections.Map<Int, String>) {}"""))
    }

    @Test
    fun `names ending in Map are not reported`() {
        val code =
            """
            val registryMap: Map<Int, Int> = emptyMap()
            class Game(val fleetMap: Map<Int, String>) {
                fun shoot(boardMap: MutableMap<Int, Int>) {
                    val shotCountMap = boardMap.values.groupBy { it }
                    val localMap: Map<Int, Int> = emptyMap()
                    val factoryMap = mapOf(1 to 2)
                }
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `suffix is case sensitive`() {
        val code =
            """
            fun f(map: Map<Int, Int>, fleetmap: Map<Int, Int>) {}
            """
        assertEquals(listOf("fleetmap", "map"), lintNameList(code))
    }

    @Test
    fun `omitted type with a map factory is reported`() {
        val initializerList =
            listOf(
                "mapOf(1 to 2)",
                "mutableMapOf(1 to 2)",
                "hashMapOf(1 to 2)",
                "emptyMap<Int, Int>()",
                "buildMap<Int, Int> { put(1, 2) }",
            )
        for (initializer in initializerList) {
            assertEquals(listOf("fleet"), lintNameList("fun f() { val fleet = $initializer }"), initializer)
        }
    }

    @Test
    fun `omitted type with a map building last call is reported`() {
        val initializerList =
            listOf(
                "list.map { it to it }.toMap()",
                "list.associate { it to it }",
                "list.associateBy { it }",
                "list.associateWith { it }",
                "list.groupBy { it }",
            )
        for (initializer in initializerList) {
            val code = "fun f(list: List<Int>) { val shotCount = $initializer }"
            assertEquals(listOf("shotCount"), lintNameList(code), initializer)
        }
    }

    @Test
    fun `member property with an omitted type and a map factory is reported`() {
        assertEquals(listOf("fleet"), lintNameList("""class Game { val fleet = mapOf(1 to 2) }"""))
    }

    @Test
    fun `omitted type with a Map suffix is not reported`() {
        val code =
            """
            fun f(list: List<Int>) {
                val fleetMap = mapOf(1 to 2)
                val shotCountMap = list.groupBy { it }
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `inferred initializers that are not maps are not reported`() {
        val code =
            """
            fun f(fleetMap: Map<Int, Int>, list: List<Int>) {
                val keys = fleetMap.keys
                val shotCount = list.groupBy { it }.size
                val shots = listOf(1, 2)
                val total = shots.sum()
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `other types are not reported`() {
        val code =
            """
            class MapView
            class Game(val size: Int, val cells: List<Int>) {
                val names: Set<String> = emptySet()
                val view: MapView = MapView()
                val table: HashMap<Int, Int> = HashMap()
            }
            fun f(count: Int, hashed: HashMap<Int, Int>) {}
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `nested and entry types are not reported`() {
        val code =
            """
            val fleet: List<Map<Int, String>> = emptyList()
            val entry: Map.Entry<Int, Int>? = null
            fun f(shots: Set<Map<Int, Int>>, pair: Map.Entry<Int, Int>) {}
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `function-typed parameter is not reported`() {
        assertEquals(emptyList(), lintNameList("""fun f(callback: (Map<Int, Int>) -> Unit) {}"""))
    }

    @Test
    fun `named parameter of a function type is not reported`() {
        assertEquals(emptyList(), lintNameList("""val handler: (fleet: Map<Int, Int>) -> Unit = {}"""))
    }

    @Test
    fun `lambda parameters without a type are not reported`() {
        val code =
            """
            fun f(list: List<Int>) {
                list.forEach { fleet -> println(fleet) }
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `override function parameter of a JDK supertype is not reported`() {
        val code =
            """
            class Impl : java.util.function.Consumer<Map<Int, Int>> {
                override fun accept(t: Map<Int, Int>) {}
            }
            """
        assertEquals(emptyList(), lintNameList(code))
    }

    @Test
    fun `non-override function next to an override is still reported`() {
        val code =
            """
            class Impl : java.util.function.Consumer<Map<Int, Int>> {
                override fun accept(t: Map<Int, Int>) {}
                fun other(fleet: Map<Int, Int>) {}
            }
            """
        assertEquals(listOf("fleet"), lintNameList(code))
    }

    @Test
    fun `override property is not reported`() {
        val code =
            """
            interface Foo {
                val fleet: Map<Int, Int>
            }
            class Impl : Foo {
                override val fleet: Map<Int, Int> get() = emptyMap()
            }
            """
        // only the interface declaration (line 2) is reported, the override (line 5) is exempt
        assertEquals(listOf(2), lintLineList(code))
    }

    @Test
    fun `override constructor property is not reported`() {
        val code =
            """
            interface Foo {
                val fleet: Map<Int, Int>
            }
            class Impl(override val fleet: Map<Int, Int>) : Foo
            """
        // only the interface declaration (line 2) is reported, the override (line 4) is exempt
        assertEquals(listOf(2), lintLineList(code))
    }

    @Test
    fun `override function parameter of a Kotlin interface is not reported`() {
        val code =
            """
            interface Sink {
                fun accept(fleet: Map<Int, Int>)
            }
            class Impl : Sink {
                override fun accept(fleet: Map<Int, Int>) {}
            }
            """
        // only the interface declaration (line 2) is reported, the override (line 5) is exempt
        assertEquals(listOf(2), lintLineList(code))
    }

    @Test
    fun `top-level val and var with a map factory are reported`() {
        val code =
            """
            val x = mapOf(1 to 2)
            var y = mutableMapOf(1 to 2)
            """
        assertEquals(listOf("x", "y"), lintNameList(code))
    }

    @Test
    fun `plain constructor parameter with a wrong name is reported`() {
        assertEquals(listOf("fleet"), lintNameList("""class Game(fleet: Map<Int, Int>)"""))
    }

    @Test
    fun `mixed file reports exactly the violating names`() {
        val code =
            """
            val registry: Map<Int, Int> = emptyMap()
            class Game(val fleet: Map<Int, String>, val sizeMap: Map<Int, Int>) {
                fun shoot(board: MutableMap<Int, Int>, okMap: Map<Int, Int>) {
                    val shotCount = board.values.groupBy { it }
                    val fine = 1
                }
            }
            """
        assertEquals(listOf("board", "fleet", "registry", "shotCount"), lintNameList(code))
    }
}
