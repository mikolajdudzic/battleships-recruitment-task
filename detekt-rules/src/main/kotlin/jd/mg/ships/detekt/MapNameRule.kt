package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty

/**
 * A property, parameter or local variable of type `Map` or `MutableMap` (declared, or implied by a map-building
 * initializer) has a name ending in `Map`.
 */
class MapNameRule(config: Config = Config.empty) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "MapName",
            severity = Severity.Style,
            description = "A Map must have a name ending in 'Map'.",
            debt = Debt.FIVE_MINS,
        )

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        TODO("not implemented")
    }

    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        TODO("not implemented")
    }
}
