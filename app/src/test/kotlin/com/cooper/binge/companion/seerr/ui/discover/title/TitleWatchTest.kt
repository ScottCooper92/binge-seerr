package com.cooper.binge.companion.seerr.ui.discover.title

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The item id Ephyra is given from the media server's web link. */
@RunWith(RobolectricTestRunner::class)
class TitleWatchTest {
    @Test
    fun `a Jellyfin web link names its item`() {
        assertEquals("abc123", itemIdOf("https://jf.example/web/index.html#!/details?id=abc123&serverId=s1"))
    }

    @Test
    fun `a newer Jellyfin link names it too`() {
        assertEquals("abc123", itemIdOf("https://jf.example/web/#/details?id=abc123"))
    }

    @Test
    fun `an Emby web link names its item`() {
        assertEquals("15", itemIdOf("https://emby.example/web/index.html#!/item?id=15&serverId=s1"))
    }

    @Test
    fun `a link with no id names nothing`() {
        assertNull(itemIdOf("https://app.plex.tv/desktop#!/server/x/details?key=%2Flibrary%2Fmetadata%2F1"))
    }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val play = WatchChoice("Ephyra", WatchVerb.Play, Intent("test.PLAY_EPHYRA"))
    private val open = WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN_JELLYFIN"))

    @Test
    fun `open launches the app that was picked`() {
        val opened = mutableListOf<String>()

        TitleWatch(listOf(play, open), "https://jf.example/web/").open(context, open) { opened += it }

        val started = shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals("test.OPEN_JELLYFIN", started?.action)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `open uses the server's web page where no app answers`() {
        val opened = mutableListOf<String>()

        TitleWatch(emptyList(), "https://jf.example/web/#/details?id=abc").open(context, null) { opened += it }

        assertEquals(listOf("https://jf.example/web/#/details?id=abc"), opened)
        assertNull(shadowOf(context as android.app.Application).nextStartedActivity)
    }

    @Test
    fun `one app opens at once and several ask, always`() {
        assertFalse(TitleWatch(listOf(play), null).asks)
        assertFalse(TitleWatch(emptyList(), "https://jf.example/").asks)
        assertTrue(TitleWatch(listOf(play, open), null).asks)
    }

    @Test
    fun `the analytics action is the verb or web`() {
        val watch = TitleWatch(listOf(play, open), null)

        assertEquals("play", watch.analyticsAction(play))
        assertEquals("open", watch.analyticsAction(open))
        assertEquals("web", watch.analyticsAction(null))
    }
}
