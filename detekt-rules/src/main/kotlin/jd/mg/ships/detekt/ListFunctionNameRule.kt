package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

private val LIST_TYPE_SET = setOf("List", "MutableList")

/** A function whose declared return type is `List` or `MutableList` has a name ending in `List`. */
class ListFunctionNameRule(config: Config = Config.empty) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "ListFunctionName",
            severity = Severity.Style,
            description = "A function returning a List must have a name ending in 'List'.",
            debt = Debt.FIVE_MINS,
        )

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        val nameElement = function.nameIdentifier ?: return
        val name = nameElement.text
        val isViolation =
            function.typeReference.isTypeOf(LIST_TYPE_SET) &&
                !function.hasModifier(KtTokens.OVERRIDE_KEYWORD) &&
                !name.endsWith("List")
        if (isViolation) {
            val message = "Function '$name' returns a List, so its name must end in 'List'."
            report(CodeSmell(issue, Entity.from(nameElement), message))
        }
    }
}
