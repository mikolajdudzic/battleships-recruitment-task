package jd.mg.ships.detekt

import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType

private const val COLLECTIONS_PACKAGE = "kotlin.collections"

/**
 * True when the declared type is one of [typeNameSet], also nullable or written with the `kotlin.collections`
 * prefix. Nested types (`Set<List<Int>>`), function types and `Map.Entry` do not match.
 */
internal fun KtTypeReference?.isTypeOf(typeNameSet: Set<String>): Boolean {
    val element = this?.typeElement
    val typeElement = if (element is KtNullableType) element.innerType else element
    if (typeElement !is KtUserType) return false
    val qualifier = typeElement.qualifier?.text
    return typeElement.referencedName in typeNameSet && (qualifier == null || qualifier == COLLECTIONS_PACKAGE)
}
