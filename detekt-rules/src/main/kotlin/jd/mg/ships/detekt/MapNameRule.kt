package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunctionType
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression

private val MAP_TYPE_SET = setOf("Map", "MutableMap")

/** Calls that build a map: the factories, or the last call of a chain such as `list.groupBy { ... }`. */
private val MAP_CALL_SET =
    setOf(
        "mapOf", "mutableMapOf", "hashMapOf", "emptyMap", "buildMap",
        "toMap", "associate", "associateBy", "associateWith", "groupBy",
    )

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
        val isMap =
            if (property.typeReference == null) {
                buildsMap(property.initializer)
            } else {
                property.typeReference.isTypeOf(MAP_TYPE_SET)
            }
        if (isMap && !property.hasModifier(KtTokens.OVERRIDE_KEYWORD)) {
            reportIfWrongName(property.nameIdentifier)
        }
    }

    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        val owner = parameter.parent?.parent
        val isFunctionTypeParameter = owner is KtFunctionType
        val isOverride =
            parameter.hasModifier(KtTokens.OVERRIDE_KEYWORD) ||
                (owner as? KtNamedFunction)?.hasModifier(KtTokens.OVERRIDE_KEYWORD) == true
        if (parameter.typeReference.isTypeOf(MAP_TYPE_SET) && !isOverride && !isFunctionTypeParameter) {
            reportIfWrongName(parameter.nameIdentifier)
        }
    }

    private fun buildsMap(initializer: KtExpression?): Boolean {
        val lastExpression = if (initializer is KtQualifiedExpression) initializer.selectorExpression else initializer
        return lastExpression is KtCallExpression && lastExpression.calleeExpression?.text in MAP_CALL_SET
    }

    private fun reportIfWrongName(nameElement: PsiElement?) {
        val name = nameElement?.text ?: return
        if (!name.endsWith("Map")) {
            report(CodeSmell(issue, Entity.from(nameElement), "'$name' is a Map, so its name must end in 'Map'."))
        }
    }
}
