package com.cooper.binge.companion.seerr.ui.tv.settings

import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.settings.ConnectionSummary
import com.cooper.binge.companion.seerr.ui.settings.ServerSummary
import com.cooper.binge.companion.seerr.ui.settings.SettingsUiState
import com.cooper.binge.companion.seerr.ui.settings.SignInKind
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.core.ui.R as UiR

private const val ADDRESS = "http://seerr.lan:5055"

/** The Settings card says what is known: a server that did not answer is its address and that it can't be reached, nothing guessed. */
@RunWith(RobolectricTestRunner::class)
class TvSettingsSummaryTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private fun summary(
        answered: Boolean,
        userName: String?,
    ): TvSettingsSummary {
        val state =
            SettingsUiState.Ready(
                connection = ConnectionSummary(ADDRESS, SignInKind.Session, userName),
                server = ServerSummary("Seerr", SeerrVariant.Seerr, null, updateAvailable = false, commitsBehind = 0, answered = answered),
                config = null,
            )
        lateinit var result: TvSettingsSummary
        rule.setContent { result = tvSettingsSummary(state, hub = null) }
        rule.waitForIdle()
        return result
    }

    @Test
    fun `a server that did not answer is its address and that it can't be reached`() {
        val card = summary(answered = false, userName = null)

        assertEquals(ADDRESS, card.title)
        assertEquals(listOf(string(UiR.string.state_error_unreachable_title)), card.lines)
        assertFalse(card.lines.any { it.contains(string(UiR.string.settings_value_unknown)) })
    }

    @Test
    fun `a user the server has not named is left out, not called unknown`() {
        val card = summary(answered = true, userName = null)

        assertEquals(listOf(ADDRESS), card.lines)
    }

    @Test
    fun `a signed in user is named once the server has answered`() {
        val card = summary(answered = true, userName = "Scott")

        assertEquals(listOf(ADDRESS, string(R.string.tv_settings_signed_in_as, "Scott")), card.lines)
    }
}
