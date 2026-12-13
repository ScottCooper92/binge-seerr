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
}
