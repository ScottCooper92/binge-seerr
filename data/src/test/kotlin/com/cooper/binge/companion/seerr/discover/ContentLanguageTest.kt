package com.cooper.binge.companion.seerr.discover

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ContentLanguageTest {
    private val english = ContentLanguageKey(locale = "en", region = "GB", streamingRegion = "GB", originalLanguage = "")
    private val german = english.copy(locale = "de")

    private fun languageIn(
        forgets: MutableList<Unit>,
        scope: CoroutineScope,
    ) = ContentLanguage(forgetTitles = { forgets += Unit }, scope = scope, deviceTag = { "en-GB" })

    @Test
    fun `a change is acted on once, as the settings are left`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            val start = language.generation.value

            language.saved(german)
            assertEquals("not while the settings are open", start, language.generation.value)
            language.settled()
            language.settled()

            assertEquals(start + 1, language.generation.value)
        }

    @Test
    fun `a save that lands after the settings were left is acted on at once`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            val start = language.generation.value

            language.settled()
            language.saved(german)

            assertEquals(start + 1, language.generation.value)
        }

    @Test
    fun `three changes are one reading, and a change put back is none`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            val start = language.generation.value

            language.saved(german)
            language.saved(german.copy(region = "DE"))
            language.saved(german.copy(region = "DE", originalLanguage = "de"))
            language.settled()
            assertEquals(start + 1, language.generation.value)

            language.entered()
            language.saved(english)
            language.saved(german.copy(region = "DE", originalLanguage = "de"))
            language.settled()
            assertEquals("back where it was, so nothing to read", start + 1, language.generation.value)
        }

    @Test
    fun `the first reading is what the screens were loaded with, and a later one does not move it`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            language.saved(german)

            language.read(german)
            language.settled()

            assertEquals(1, language.generation.value)
        }

    @Test
    fun `titles kept in the old language are forgotten once for each change, and not for a save that changes nothing`() =
        runTest(UnconfinedTestDispatcher()) {
            val forgets = mutableListOf<Unit>()
            val language = languageIn(forgets, backgroundScope)
            language.read(english)

            language.saved(english)
            assertEquals(0, forgets.size)
            language.saved(german)
            language.saved(german)

            assertEquals(1, forgets.size)
        }

    @Test
    fun `names are kept under the account's language, so a change does not read from the old ones`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            val before = language.tag

            language.saved(german)

            assertNotEquals(before, language.tag)
        }

    @Test
    fun `a page kept across visits that is entered again waits for the close`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            language.settled()
            language.entered()
            val before = language.generation.value

            language.saved(german)
            language.saved(english)
            language.settled()

            assertEquals(before, language.generation.value)
        }

    @Test
    fun `a listener reloads when the reading moves, and not for one that moved before it was attached`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english)
            language.saved(german)
            language.settled()
            var reloads = 0

            language.onSettled(backgroundScope) { reloads++ }
            assertEquals(0, reloads)
            language.saved(english)
            language.settled()

            assertEquals(1, reloads)
        }

    private val serverEnglish = ContentLanguageKey(locale = "en", region = "GB", streamingRegion = "GB", originalLanguage = "")
    private val nothingChosen = ContentLanguageKey.Blank

    @Test
    fun `a change to the server's defaults moves what is on screen for a user who chose none of them`() =
        runTest(UnconfinedTestDispatcher()) {
            val forgets = mutableListOf<Unit>()
            val language = languageIn(forgets, backgroundScope)
            language.read(nothingChosen, serverEnglish)
            language.settled()
            val start = language.generation.value
            val tag = language.tag

            language.serverDefaultsSaved(serverEnglish.copy(locale = "de"))
            language.settled()

            assertEquals(start + 1, language.generation.value)
            assertEquals("the names kept in the old language are forgotten", 1, forgets.size)
            assertNotEquals("and are kept again under the new one", tag, language.tag)
        }

    @Test
    fun `a change to a default the user chose themselves moves nothing`() =
        runTest(UnconfinedTestDispatcher()) {
            val forgets = mutableListOf<Unit>()
            val language = languageIn(forgets, backgroundScope)
            language.read(english, serverEnglish)
            language.settled()
            val start = language.generation.value

            language.serverDefaultsSaved(serverEnglish.copy(locale = "de", region = "DE", streamingRegion = "DE"))
            language.settled()

            assertEquals(start, language.generation.value)
            assertEquals(0, forgets.size)
        }

    @Test
    fun `a default changed while the settings are closed is acted on at once, and one put back is none`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.readQuietly(nothingChosen, serverEnglish)
            val start = language.generation.value

            language.serverDefaultsSaved(serverEnglish.copy(originalLanguage = "ja"))
            assertEquals(start + 1, language.generation.value)

            language.serverDefaultsSaved(serverEnglish.copy(originalLanguage = "ja"))
            assertEquals("a save that changes nothing reads nothing", start + 1, language.generation.value)
        }

    @Test
    fun `the server's defaults say nothing until the user's own values are read`() =
        runTest(UnconfinedTestDispatcher()) {
            val forgets = mutableListOf<Unit>()
            val language = languageIn(forgets, backgroundScope)

            language.serverDefaultsSaved(serverEnglish)

            assertEquals(0, language.generation.value)
            assertEquals(0, forgets.size)
            assertEquals(false, language.isRead)
        }

    @Test
    fun `a quiet reading does not replace what the settings page read first`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            language.read(english, serverEnglish)

            language.readQuietly(nothingChosen, serverEnglish)
            language.serverDefaultsSaved(serverEnglish.copy(locale = "de"))
            language.settled()

            assertEquals("the user's own choice still stands", 0, language.generation.value)
        }

    private class CountingTitles : TitleListRepository {
        var reads = 0

        override suspend fun supports(source: TitleSource) = false

        override suspend fun load(
            source: TitleSource,
            page: Int,
        ): TitlePage = error("not read")

        override suspend fun genres(kind: TitleKind): List<GenreTile> = emptyList()

        override suspend fun genreNames(kind: TitleKind): Map<Int, String> {
            reads++
            return mapOf(35 to "Genre $reads")
        }
    }

    /** The server answers in the account's language, not the device's: the genre names are kept under it, so a change reads them again. */
    @Test
    fun `genre names are read again in the language the account changed to`() =
        runTest(UnconfinedTestDispatcher()) {
            val language = languageIn(mutableListOf(), backgroundScope)
            val titles = CountingTitles()
            val names = GenreNameSource(titles) { language.tag }
            language.read(english)

            assertEquals(mapOf(35 to "Genre 1"), names.names(TitleKind.Movie))
            assertEquals(mapOf(35 to "Genre 1"), names.names(TitleKind.Movie))
            language.saved(german)

            assertEquals(mapOf(35 to "Genre 2"), names.names(TitleKind.Movie))
            assertEquals(2, titles.reads)
        }
}
