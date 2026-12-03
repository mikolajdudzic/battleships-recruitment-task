package jd.mg.ships.detekt

import io.gitlab.arturbosch.detekt.api.Finding
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtNamedDeclaration

/** Sorted names of the declarations the findings point at (the rule may report the declaration or its name). */
internal fun List<Finding>.reportedNameList(): List<String> =
    map { PsiTreeUtil.getParentOfType(it.entity.ktElement, KtNamedDeclaration::class.java, false)?.name.orEmpty() }
        .sorted()
