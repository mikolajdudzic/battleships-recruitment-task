package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** Registers the naming rules of the project under the rule set id `ships-naming`. */
class NamingRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "ships-naming"

    override fun instance(config: Config): RuleSet =
        RuleSet(ruleSetId, listOf(ListFunctionNameRule(config), MapNameRule(config)))
}
