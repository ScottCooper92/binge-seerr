package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.ui.users.settings.AgentSettings
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of the account's own settings the sheet offers, and how its notification agents read. */
class TvAccountSettingsRowsTest {
    private val always =
        listOf(AccountSettingRow.DisplayLanguage, AccountSettingRow.DiscoverRegion, AccountSettingRow.OriginalLanguage)

    @Test
    fun everyAccountHasItsLanguageRegionAndDiscoverLanguage() {
        assertEquals(always, accountSettingRows(GeneralSettings(), notifications = null))
    }

    @Test
    fun aStreamingRegionIsOfferedOnlyWhereTheServerKeepsOne() {
        val rows = accountSettingRows(GeneralSettings(streamingRegion = "GB"), notifications = null)

        assertTrue(AccountSettingRow.StreamingRegion in rows)
        assertFalse(AccountSettingRow.StreamingRegion in accountSettingRows(GeneralSettings(streamingRegion = null), null))
    }

    @Test
    fun theWatchlistSyncSwitchesAreOfferedOnlyWhereTheServerSyncsOne() {
        val rows = accountSettingRows(GeneralSettings(watchlistSyncMovies = false, watchlistSyncTv = null), null)

        assertTrue(AccountSettingRow.WatchlistSyncMovies in rows)
        assertFalse(AccountSettingRow.WatchlistSyncTv in rows)
    }

    @Test
    fun notificationsIsARowOnceItsOwnReadHasAnswered() {
        assertFalse(AccountSettingRow.Notifications in accountSettingRows(GeneralSettings(), null))
        assertEquals(AccountSettingRow.Notifications, accountSettingRows(GeneralSettings(), NotificationSettings()).last())
    }

    @Test
    fun theAgentsListedAreThoseOnThePageWithASwitchWhereTheyHaveOne() {
        val rows = accountAgentRows(NotificationSettings())

        assertEquals(NotificationAgent.entries.filter { it.onPage }, rows.map { it.agent })
        assertTrue(rows.first { it.agent == NotificationAgent.Email }.switchable)
        assertFalse(rows.first { it.agent == NotificationAgent.Pushover }.switchable)
    }

    @Test
    fun anAgentIsOnWhereItsSwitchIsOnOrItsKeyIsSet() {
        val settings =
            NotificationSettings(agents = mapOf(NotificationAgent.Email to AgentSettings(enabled = true)))

        assertTrue(accountAgentRows(settings).first { it.agent == NotificationAgent.Email }.on)
        assertFalse(accountAgentRows(settings).first { it.agent == NotificationAgent.Discord }.on)
    }

    private val order = listOf("en", "fr", "ja", "ko")

    @Test
    fun pressingALanguageAddsItAndKeepsTheTwoAlreadySaved() {
        assertEquals("en|fr|ja", toggledLanguages("en|ja", "fr", order))
    }

    @Test
    fun pressingAChosenLanguageTakesOffOnlyThatOne() {
        assertEquals("ja", toggledLanguages("en|ja", "en", order))
    }

    @Test
    fun theLastLanguageTakenOffLeavesAllNotTheServersDefault() {
        assertEquals("all", toggledLanguages("ja", "ja", order))
    }

    @Test
    fun aLanguageAddedToAllOrTheDefaultIsTheOnlyOne() {
        assertEquals("ko", toggledLanguages("all", "ko", order))
        assertEquals("ko", toggledLanguages("", "ko", order))
        assertEquals("ko", toggledLanguages("server", "ko", order))
    }

    @Test
    fun aSavedLanguageThatTheServersListLacksIsKeptAndComesLast() {
        assertEquals("en|xx", toggledLanguages("xx", "en", order))
    }

    @Test
    fun theTickedValuesAreTheDefaultAllOrEachLanguageChosen() {
        assertEquals(setOf(""), selectedLanguages(""))
        assertEquals(setOf(""), selectedLanguages("server"))
        assertEquals(setOf("all"), selectedLanguages("all"))
        assertEquals(setOf("en", "ja"), selectedLanguages("en|ja"))
    }

    @Test
    fun anAccountWithTwoLanguagesKeepsThemWhenOneMoreIsPressedAndLosesThemOnlyToDefaultOrAll() {
        val twoSet = GeneralSettings(originalLanguage = "en|ja")
        val press = { value: String -> Picker.OriginalLanguage.apply(twoSet, value, order).originalLanguage }

        assertEquals("en|fr|ja", press("fr"))
        assertEquals("ja", press("en"))
        assertEquals("", press(""))
        assertEquals("all", press("all"))
        assertTrue(Picker.OriginalLanguage.multiple)
        assertFalse(Picker.DiscoverRegion.multiple)
    }
}
