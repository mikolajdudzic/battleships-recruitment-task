package jd.mg.ships.bot

/** The rules of ADR 0003 for a source file of the bot or of the rules core, as a function that tests can check. */
internal object ImportScan {
    private const val ROOT = "jd.mg.ships"
    private val referencePattern = Regex("""jd\.mg\.ships\.[a-z]+(\.[a-z]+)*""")
    private val jdkPattern = Regex("""\bjavax?\.[a-z]+""")

    /**
     * Problems of [text]: the package is not [ownPackage]; an import outside `kotlin.`, `jd.mg.ships.tournament.api.`
     * and [ownPackage]; a reference to another package of `jd.mg.ships` anywhere in the text, which catches names
     * written in full; a reference to `java.` or `javax.` anywhere, with or without an import.
     */
    fun problemList(text: String, ownPackage: String): List<String> {
        val packagePattern = Regex("""(?m)^package ${Regex.escape(ownPackage)}\s*$""")
        val packageProblem: List<String> = if (packagePattern.containsMatchIn(text)) emptyList() else listOf("package")
        val importProblem: List<String> = importList(text).filterNot { isAllowedImport(it, ownPackage) }
        val referenceProblem: List<String> = referencePattern.findAll(text).map { it.value }
            .filterNot { isAllowedReference(it, ownPackage) }
            .toList()
        val jdkProblem: List<String> = jdkPattern.findAll(text).map { it.value }.toList()

        return packageProblem + importProblem + referenceProblem + jdkProblem
    }

    private fun importList(text: String): List<String> =
        text.lines().filter { it.startsWith("import ") }.map { it.removePrefix("import ").trim() }

    private fun isAllowedImport(import: String, ownPackage: String): Boolean =
        import.startsWith("kotlin.") || import.startsWith("$ROOT.tournament.api.") || import.startsWith("$ownPackage.")

    private fun isAllowedReference(reference: String, ownPackage: String): Boolean =
        reference.startsWith("$ROOT.tournament.api") || reference == ownPackage || reference.startsWith("$ownPackage.")
}
