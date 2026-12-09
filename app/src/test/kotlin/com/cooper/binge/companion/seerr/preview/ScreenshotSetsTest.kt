package com.cooper.binge.companion.seerr.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The multipreviews that frames run in the pull request set are a subset of the full set, and no frame drops out of it
 * unseen (#3094).
 *
 * `app/src/screenshotMatrices` holds two copies of `SeerrPreviewMatrices.kt`: `full`, which the push and the nightly
 * validate, and `pr`, which a pull request validates with `-Pscreenshots.set=pr`. A frame whose annotation has no
 * `@Preview` in the `pr` copy renders nothing there, and the validate task ignores a reference nothing produces, so it
 * would pass without ever being looked at. This is the check that says so.
 *
 * Every frame must have a cell in the `pr` copy, with one exception, [NIGHTLY_ONLY]. A frame that exists for a second
 * locale or a small font scale is looked at by the nightly and not on a pull request. The list is one place, here, so
 * adding to it is a visible decision in a diff.
 *
 * The test reads the source trees with `java.io.File`, which Gradle cannot see, so `app/build.gradle.kts` declares
 * them as inputs of the unit-test tasks. Copy that wiring with the test, or a change to a frame alone is a cached pass.
 */
class ScreenshotSetsTest {
    @Test
    fun `both copies declare the same annotations, and the pr cells are a subset of the full ones`() {
        val full = cells(read("src/screenshotMatrices/full/kotlin"))
        val pr = cells(read("src/screenshotMatrices/pr/kotlin"))
        assertTrue("found no annotations; is the working directory the module?", full.isNotEmpty())

        assertEquals("the copies must name the same annotations", full.keys, pr.keys)
        full.forEach { (name, fullCells) ->
            assertTrue("$name: the pr copy has a cell the full copy lacks", fullCells.containsAll(pr.getValue(name)))
        }
    }

    @Test
    fun `every frame has a cell in the pr copy unless its annotation is nightly only`() {
        val pr = cells(read("src/screenshotMatrices/pr/kotlin"))
        val frames = frameAnnotations(read("src/screenshots/kotlin"))
        assertTrue("found no frames; is the working directory the module?", frames.isNotEmpty())

        val unseen =
            frames.filter { annotations ->
                val rendered = annotations.any { it == "Preview" || pr[it].orEmpty().isNotEmpty() }
                !rendered && !annotations.all { it in NIGHTLY_ONLY }
            }
        assertEquals("frames with no cell on a pull request and not on the nightly-only list", emptyList<List<String>>(), unseen)
    }

    @Test
    fun `the nightly-only list is exactly the annotations with no pr cell`() {
        val pr = cells(read("src/screenshotMatrices/pr/kotlin"))

        assertEquals(NIGHTLY_ONLY, pr.filterValues { it.isEmpty() }.keys)
    }

    @Test
    fun `an annotation lists its cells, including none`() {
        val source =
            """
            @Preview(name = "a", uiMode = 1)
            @Preview(
                name = "b",
            )
            annotation class Two
            annotation class None
            """.trimIndent()

        assertEquals(mapOf("Two" to setOf("a", "b"), "None" to emptySet()), cells(listOf(source)))
    }

    @Test
    fun `a frame is its test's annotations`() {
        val source =
            """
            @PreviewTest
            @SeerrScreenPreviews
            @Composable
            fun A() = Unit

            @PreviewTest
            @Preview(name = "banner")
            @Composable
            fun B() = Unit
            """.trimIndent()

        assertEquals(listOf(listOf("SeerrScreenPreviews"), listOf("Preview")), frameAnnotations(listOf(source)))
    }

    private fun read(dir: String): List<String> =
        File(dir)
            .walkTopDown()
            .filter { it.extension == "kt" }
            .map { it.readText() }
            .toList()

    /** Each annotation class's `@Preview` cell names: the ones above its declaration, back to the previous one. */
    private fun cells(sources: List<String>): Map<String, Set<String>> {
        val name = Regex("""name = "([^"]+)"""")
        val declaration = Regex("""^annotation class (\w+)""")
        val result = mutableMapOf<String, Set<String>>()
        sources.forEach { source ->
            var pending = emptySet<String>()
            var depth = 0
            source.lines().forEach { line ->
                if (depth > 0 || line.startsWith("@Preview(")) {
                    depth += line.count { it == '(' } - line.count { it == ')' }
                    name.find(line)?.let { pending = pending + it.groupValues[1] }
                }
                declaration.find(line)?.let {
                    result[it.groupValues[1]] = pending
                    pending = emptySet()
                }
            }
        }
        return result
    }

    /** The annotations, other than `@PreviewTest`, on each `@PreviewTest` function. */
    private fun frameAnnotations(sources: List<String>): List<List<String>> =
        sources.flatMap { source ->
            val lines = source.lines()
            lines.indices.filter { lines[it].trim() == "@PreviewTest" }.map { start ->
                lines
                    .drop(start + 1)
                    .takeWhile { it.trim().startsWith("@") && it.trim() != "@Composable" }
                    .map { Regex("""@(\w+)""").find(it)!!.groupValues[1] }
            }
        }

    private companion object {
        /**
         * The annotations whose frames are validated only by the nightly, because they exist to check a second locale or a
         * small font scale and a pull request does not need to look at them. The reviewer does not read every frame, and
         * the nightly catches a regression in these the day after. Add a name only for the same reason.
         */
        val NIGHTLY_ONLY =
            setOf(
                "SeerrSpanishPreviews",
                "SeerrExpandedSpanishPreviews",
                "SeerrFontScale13Previews",
                "SeerrFontScale13ComponentPreviews",
                "SeerrTvSpanishScreenPreviews",
                "SeerrTvFontScaleScreenPreviews",
            )
    }
}
