package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.ui.users.settings.AgentField
import com.cooper.binge.companion.seerr.ui.users.settings.AgentSettings
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationType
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

    private val phoneSetUp =
        NotificationSettings(
            agents =
                NotificationAgent.entries.associateWith { AgentSettings(serverEnabled = true) },
            discordIds = listOf("1234"),
        ).set(AgentField.TelegramChatId, "99").set(AgentField.PushbulletToken, "token")

    private fun NotificationSettings.standing(agent: NotificationAgent) = accountAgentRows(this).first { it.agent == agent }.standing

    @Test
    fun theAgentsListedAreThoseOnThePage() {
        assertEquals(NotificationAgent.entries.filter { it.onPage }, accountAgentRows(NotificationSettings()).map { it.agent })
    }

    @Test
    fun anAgentToldAboutSomeEventsSaysHowManyOfThoseOffered() {
        val settings =
            phoneSetUp.update(NotificationAgent.Email) {
                it.copy(
                    types =
                        NotificationType.MediaApproved.bit or NotificationType.IssueComment.bit,
                )
            }

        // A user who is not a moderator is offered the 7 events that are not for one.
        assertEquals(AgentStanding.Events(on = 2, offered = 7), settings.standing(NotificationAgent.Email))
        assertEquals(AgentStanding.Events(on = 2, offered = 11), settings.copy(isModerator = true).standing(NotificationAgent.Email))
    }

    @Test
    fun anAgentToldAboutNothingIsOnWithNoEvents() {
        assertEquals(AgentStanding.Events(on = 0, offered = 7), phoneSetUp.standing(NotificationAgent.Email))
    }

    @Test
    fun anAgentTheServerHasOffSaysSoWhateverTheChoicesAre() {
        val off =
            phoneSetUp.update(NotificationAgent.Email) { it.copy(serverEnabled = false, types = NotificationType.MediaApproved.bit) }

        assertEquals(AgentStanding.OffOnServer, off.standing(NotificationAgent.Email))
    }

    @Test
    fun anAgentThatStillNeedsATypedValueIsSetUpOnThePhone() {
        val blank = NotificationSettings(agents = NotificationAgent.entries.associateWith { AgentSettings(serverEnabled = true) })

        listOf(NotificationAgent.Discord, NotificationAgent.Telegram, NotificationAgent.Pushbullet, NotificationAgent.Pushover)
            .forEach { assertEquals(it.name, AgentStanding.SetUpOnPhone, blank.standing(it)) }
        assertEquals(AgentStanding.Events(on = 0, offered = 7), blank.standing(NotificationAgent.Email))
    }

    @Test
    fun anAgentWithAServerSwitchSaysItIsOffBeforeItAsksForAValue() {
        val settings =
            NotificationSettings(
                agents = NotificationAgent.entries.associateWith { AgentSettings(serverEnabled = false) },
            )

        // A phone cannot turn the server's switch on, so it is said first for the agents that have one.
        assertEquals(AgentStanding.OffOnServer, settings.standing(NotificationAgent.Discord))
        assertEquals(AgentStanding.OffOnServer, settings.standing(NotificationAgent.Telegram))
        assertEquals(AgentStanding.SetUpOnPhone, settings.standing(NotificationAgent.Pushbullet))
        assertEquals(AgentStanding.SetUpOnPhone, settings.standing(NotificationAgent.Pushover))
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
