package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class ListFunctionNameRuleTest {
    private val rule = ListFunctionNameRule()

    private fun lintNames(code: String): List<String> = rule.lint(code.trimIndent()).reportedNames()

    @Test
    fun `block body with a wrong name is reported`() {
        assertEquals(listOf("cells"), lintNames("""fun cells(): List<Int> { return emptyList() }"""))
    }

    @Test
    fun `expression body with a wrong name is reported`() {
        assertEquals(listOf("cells"), lintNames("""fun cells(): List<Int> = emptyList()"""))
    }

    @Test
    fun `MutableList with a wrong name is reported`() {
        assertEquals(listOf("cells"), lintNames("""fun cells(): MutableList<Int> = mutableListOf()"""))
    }

    @Test
    fun `nullable List with a wrong name is reported`() {
        assertEquals(listOf("cells"), lintNames("""fun cells(): List<Int>? = null"""))
    }

    @Test
    fun `qualified kotlin collections List is reported`() {
        assertEquals(listOf("cells"), lintNames("""fun cells(): kotlin.collections.List<Int> = emptyList()"""))
    }

    @Test
    fun `member, local, extension, bodyless and generic functions are reported`() {
        val code =
            """
            class Board { fun members(): List<Int> = emptyList() }
            fun outer(): Int {
                fun locals(): List<Int> = emptyList()
                return locals().size
            }
            fun String.extensions(): List<Char> = toList()
            interface Source { fun bodyless(): List<Int> }
            fun <T> generics(): List<T> = emptyList()
            """
        val expected = listOf("bodyless", "extensions", "generics", "locals", "members")
        assertEquals(expected, lintNames(code))
    }

    @Test
    fun `names ending in List are not reported`() {
        val code =
            """
            fun shipCellList(): List<Int> = emptyList()
            fun neighbourList(): MutableList<Int> = mutableListOf()
            fun markList(): List<Int>? = null
            fun String.charList(): List<Char> = toList()
            class Board { fun cellList(): List<Int> = emptyList() }
            """
        assertEquals(emptyList(), lintNames(code))
    }

    @Test
    fun `suffix is case sensitive`() {
        assertEquals(listOf("cellslist"), lintNames("""fun cellslist(): List<Int> = emptyList()"""))
    }

    @Test
    fun `override is not reported`() {
        val code =
            """
            class Impl : java.util.function.Supplier<List<Int>> {
                override fun get(): List<Int> = emptyList()
            }
            """
        assertEquals(emptyList(), lintNames(code))
    }

    @Test
    fun `non-override next to an override is still reported`() {
        val code =
            """
            class Impl : java.util.function.Supplier<List<Int>> {
                override fun get(): List<Int> = emptyList()
                fun cells(): List<Int> = emptyList()
            }
            """
        assertEquals(listOf("cells"), lintNames(code))
    }

    @Test
    fun `function with no declared return type is not checked`() {
        // PSI limit, see CODE_STYLE
        assertEquals(emptyList(), lintNames("""fun cells() = listOf(1, 2)"""))
    }

    @Test
    fun `other return types are not reported`() {
        val code =
            """
            class ListItem
            fun a(): Set<Int> = emptySet()
            fun b(): Map<Int, Int> = emptyMap()
            fun c(): Int = 1
            fun d(): Unit {}
            fun e() {}
            fun f(): ListItem = ListItem()
            fun g(): ArrayList<Int> = ArrayList()
            fun h(cells: List<Int>): Int = cells.sum()
            """
        assertEquals(emptyList(), lintNames(code))
    }

    @Test
    fun `nested collections are not reported`() {
        val code =
            """
            fun a(): Set<List<Int>> = emptySet()
            fun b(): Map<Int, List<Int>> = emptyMap()
            """
        assertEquals(emptyList(), lintNames(code))
    }

    @Test
    fun `mixed file reports exactly the violating names`() {
        val code =
            """
            fun cells(): List<Int> = emptyList()
            fun shipCellList(): List<Int> = emptyList()
            class Board {
                fun neighbours(): MutableList<Int> = mutableListOf()
                fun marks(): List<Int>? = null
                fun fine(): Int = 1
            }
            """
        assertEquals(listOf("cells", "marks", "neighbours"), lintNames(code))
    }
}
