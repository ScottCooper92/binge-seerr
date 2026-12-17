package com.cooper.binge.companion.seerr.ui.requests

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which apps Watch offers a title, in which order, and what its button says for them. */
@RunWith(RobolectricTestRunner::class)
class WatchChoicesTest {
    private val item = ServiceItem(serverUrl = "https://jf.example", itemId = "abc", tmdbType = "movie", tmdbId = 603)
    private val ephyra = "com.cooper.homelab.ephyra"
    private val launcher = Intent("test.LAUNCH")

    private val show = item.copy(tmdbType = TMDB_TYPE_SHOW)

    private fun choices(
        debug: Boolean = false,
        kind: ServiceKind? = ServiceKind.Jellyfin,
        launcherFor: Set<String> = emptySet(),
        title: ServiceItem = item,
        answers: (Intent) -> Boolean,
    ) = watchChoices(kind, title, debug, { launcher.takeIf { _ -> it in launcherFor } }, answers)

    private fun answering(vararg actions: String): (Intent) -> Boolean = { it.action in actions }

    @Test
    fun `an Ephyra that answers the play contract plays`() {
        val found = choices(answers = answering(EPHYRA_ACTION_PLAY_ITEM, EPHYRA_ACTION_OPEN_ITEM))

        assertEquals(listOf(WatchVerb.Play), found.map { it.verb })
        assertEquals(EPHYRA_ACTION_PLAY_ITEM, found.single().intent.action)
        assertEquals(ephyra, found.single().intent.`package`)
        assertEquals("abc", found.single().intent.getStringExtra(EPHYRA_EXTRA_ITEM_ID))
        assertEquals(603, found.single().intent.getIntExtra(EPHYRA_EXTRA_TMDB_ID, 0))
    }

    @Test
    fun `an Ephyra that only answers the open contract opens`() {
        val found = choices(answers = answering(EPHYRA_ACTION_OPEN_ITEM))

        assertEquals(listOf(WatchVerb.Open), found.map { it.verb })
        assertEquals(EPHYRA_ACTION_OPEN_ITEM, found.single().intent.action)
    }

    @Test
    fun `a show is never played, so an Ephyra that answers both opens it`() {
        val found = choices(title = show, answers = answering(EPHYRA_ACTION_PLAY_ITEM, EPHYRA_ACTION_OPEN_ITEM))

        assertEquals(listOf(WatchVerb.Open), found.map { it.verb })
        assertEquals(EPHYRA_ACTION_OPEN_ITEM, found.single().intent.action)
    }

    @Test
    fun `an Ephyra that only answers the play contract gets no choice for a show`() {
        assertEquals(emptyList<WatchChoice>(), choices(title = show, answers = answering(EPHYRA_ACTION_PLAY_ITEM)))
    }

    @Test
    fun `a show with Ephyra and the official app offers two opens, labelled as the shared open`() {
        val found = choices(title = show, launcherFor = setOf(JELLYFIN_MOBILE_PACKAGE), answers = answering(EPHYRA_ACTION_OPEN_ITEM))

        assertEquals(listOf(WatchVerb.Open, WatchVerb.Open), found.map { it.verb })
        assertEquals(WatchLabel.Shared(WatchVerb.Open), found.watchLabel())
    }

    @Test
    fun `a show with one app is labelled Open in that app`() {
        val found = choices(title = show, answers = answering(EPHYRA_ACTION_PLAY_ITEM, EPHYRA_ACTION_OPEN_ITEM))

        assertEquals(WatchLabel.InApp(WatchVerb.Open, "Ephyra"), found.watchLabel())
    }

    @Test
    fun `the official phone app opens through its launcher intent`() {
        val found = choices(launcherFor = setOf(JELLYFIN_MOBILE_PACKAGE)) { false }

        assertEquals(listOf(WatchChoice("Jellyfin", WatchVerb.Open, launcher)), found)
    }

    @Test
    fun `plays come first`() {
        val found = choices(launcherFor = setOf(JELLYFIN_MOBILE_PACKAGE), answers = answering(EPHYRA_ACTION_PLAY_ITEM))

        assertEquals(listOf("Ephyra" to WatchVerb.Play, "Jellyfin" to WatchVerb.Open), found.map { it.appName to it.verb })
    }

    @Test
    fun `a debug build also tries Ephyra's debug package`() {
        val onlyDebug: (Intent) -> Boolean = { it.`package` == "$ephyra.debug" && it.action == EPHYRA_ACTION_PLAY_ITEM }

        assertEquals(emptyList<WatchChoice>(), choices(debug = false, answers = onlyDebug))
        assertEquals("$ephyra.debug", choices(debug = true, answers = onlyDebug).single().intent.`package`)
    }

    @Test
    fun `no app, or a server with no phone app, offers nothing`() {
        assertEquals(emptyList<WatchChoice>(), choices { false })
        assertEquals(emptyList<WatchChoice>(), choices(kind = ServiceKind.Emby, answers = answering(EPHYRA_ACTION_PLAY_ITEM)))
        assertEquals(emptyList<WatchChoice>(), choices(kind = null, answers = answering(EPHYRA_ACTION_PLAY_ITEM)))
    }

    private fun choice(
        verb: WatchVerb,
        name: String = "App",
    ) = WatchChoice(name, verb, Intent("test.$name"))

    @Test
    fun `no choice has no label`() {
        assertNull(emptyList<WatchChoice>().watchLabel())
    }

    @Test
    fun `one choice is named by its verb and app`() {
        assertEquals(WatchLabel.InApp(WatchVerb.Play, "Ephyra"), listOf(choice(WatchVerb.Play, "Ephyra")).watchLabel())
        assertEquals(WatchLabel.InApp(WatchVerb.Open, "Jellyfin"), listOf(choice(WatchVerb.Open, "Jellyfin")).watchLabel())
    }

    @Test
    fun `several that all play say Play, all open say Open, mixed say Watch`() {
        assertEquals(WatchLabel.Shared(WatchVerb.Play), listOf(choice(WatchVerb.Play, "A"), choice(WatchVerb.Play, "B")).watchLabel())
        assertEquals(WatchLabel.Shared(WatchVerb.Open), listOf(choice(WatchVerb.Open, "A"), choice(WatchVerb.Open, "B")).watchLabel())
        assertEquals(WatchLabel.Shared(null), listOf(choice(WatchVerb.Open, "A"), choice(WatchVerb.Play, "B")).watchLabel())
    }

    @Test
    fun `a verb's icon is the play arrow or the open-in-new mark`() {
        assertEquals(Icons.Filled.PlayArrow, WatchVerb.Play.icon)
        assertEquals(Icons.AutoMirrored.Filled.OpenInNew, WatchVerb.Open.icon)
    }
}
