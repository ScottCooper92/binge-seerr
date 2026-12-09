import java.io.File

/**
 * The frames the pull request set of screenshots has no cell for.
 *
 * `app/src/screenshotMatrices/pr` leaves some multipreview annotations with no `@Preview` (the nightly-only ones, see
 * `ScreenshotSetsTest`). A frame wearing only those has nothing to render, and the plugin fails it with "@Preview annotation is
 * required for @PreviewTest". [unrenderedFrames] names those frames so the validate task can leave them out of a pull request run.
 */
object ScreenshotSets {
    private val declaration = Regex("""^annotation class (\w+)""")
    private val screenshotClass = Regex("""^\s*(?:\w+\s+)*class\s+(\w+ScreenshotTest)\b""")
    private val packageLine = Regex("""^package\s+([\w.]+)""")
    private val annotation = Regex("""^\s*@(\w+)""")
    private val function = Regex("""^\s*(?:\w+\s+)*fun\s+(\w+)\(""")

    /** The annotations of the `pr` copy that carry no `@Preview`. */
    fun emptyAnnotations(matrices: File): Set<String> {
        val empty = mutableSetOf<String>()
        matrices.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            var cells = 0
            var depth = 0
            file.readLines().forEach { line ->
                if (depth > 0 || line.startsWith("@Preview(")) {
                    if (depth == 0) cells++
                    depth += line.count { it == '(' } - line.count { it == ')' }
                }
                declaration.find(line)?.let {
                    if (cells == 0) empty += it.groupValues[1]
                    cells = 0
                }
            }
        }
        return empty
    }

    /** `package.Class.function` for each frame whose annotations are all in [empty], the form `excludeTestsMatching` takes. */
    fun unrenderedFrames(
        frames: File,
        empty: Set<String>,
    ): List<String> =
        frames
            .walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { file ->
                val lines = file.readLines()
                val pkg = lines.firstNotNullOfOrNull { packageLine.find(it)?.groupValues?.get(1) }.orEmpty()
                var owner = ""
                var pending: MutableList<String>? = null
                val out = mutableListOf<String>()
                lines.forEach { line ->
                    screenshotClass.find(line)?.let { owner = it.groupValues[1] }
                    val name = annotation.find(line)?.groupValues?.get(1)
                    when {
                        name == "PreviewTest" -> pending = mutableListOf()
                        name != null -> pending?.add(name)
                        else ->
                            function.find(line)?.let { fn ->
                                val seen = pending.orEmpty().filter { it != "Composable" }
                                if (seen.isNotEmpty() && seen.all { it in empty }) out += "$pkg.$owner.${fn.groupValues[1]}"
                                pending = null
                            }
                    }
                }
                out
            }.toList()
}
