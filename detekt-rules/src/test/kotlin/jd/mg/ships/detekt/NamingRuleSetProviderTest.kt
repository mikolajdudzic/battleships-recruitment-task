package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NamingRuleSetProviderTest {
    @Test
    fun `rule set id is ships-naming`() {
        assertEquals("ships-naming", NamingRuleSetProvider().ruleSetId)
    }

    @Test
    fun `rule set provides both naming rules`() {
        val ruleList = NamingRuleSetProvider().instance(Config.empty).rules
        assertEquals(2, ruleList.size)
        assertTrue(ruleList.any { it is ListFunctionNameRule })
        assertTrue(ruleList.any { it is MapNameRule })
    }

    @Test
    fun `rule issue ids are the configurable names`() {
        assertEquals("ListFunctionName", ListFunctionNameRule().issue.id)
        assertEquals("MapName", MapNameRule().issue.id)
    }
}
