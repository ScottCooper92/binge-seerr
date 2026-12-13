package com.cooper.binge.companion.seerr.ui.hub

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How often the shell's hub is seen to answer again: only a change from down to up counts, so a server that keeps failing is never a recovery. */
@RunWith(RobolectricTestRunner::class)
class HubRecoveriesTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private var hub by mutableStateOf<HubUiState>(HubUiState.Loading)
    private var count = 0

    private fun down() = HubUiState.Error(ConnectionHealth.Unreachable)

    private fun up() =
        HubUiState.Ready(
            server = HubServer("https://s/", "Seerr", SeerrVariant.Seerr, null, false, 0),
            health = ConnectionHealth.Healthy,
            overview = HubOverview(),
            downloading = emptyList(),
            bingeStatus = BingeStatus.Hidden,
        )

    private fun start() {
        rule.setContent { count = rememberHubRecoveries(hub) }
        rule.waitForIdle()
    }

    private fun move(to: HubUiState) {
        hub = to
        rule.waitForIdle()
    }

    @Test
    fun `a server that is up from the start is no recovery`() {
        start()

        move(up())

        assertEquals(0, count)
    }

    @Test
    fun `down then up is one recovery, and staying up is not another`() {
        start()

        move(down())
        move(up())
        move(up().copy(health = ConnectionHealth.Healthy))

        assertEquals(1, count)
    }

    @Test
    fun `a server that keeps failing is never a recovery`() {
        start()

        move(down())
        move(HubUiState.Error(ConnectionHealth.CouldNotLoad))
        move(down())

        assertEquals(0, count)
    }

    @Test
    fun `checking is neither an answer nor a recovery, and each later recovery counts`() {
        start()
        move(down())
        move(HubUiState.Loading)
        assertEquals(0, count)

        move(up())
        move(down())
        move(up())

        assertEquals(2, count)
    }

    @Test
    fun `an account that loads after failing is one recovery`() {
        var account by mutableStateOf<AccountBarState>(AccountBarState.Loading)
        var accountCount = 0
        rule.setContent { accountCount = rememberAccountRecoveries(account) }
        val bar = AccountBarState.Ready(AccountBar(HubAccount(1, "a", false, null), null))

        account = bar
        rule.waitForIdle()
        assertEquals(0, accountCount)

        account = AccountBarState.Absent
        rule.waitForIdle()
        account = AccountBarState.Absent
        rule.waitForIdle()
        account = bar
        rule.waitForIdle()

        assertEquals(1, accountCount)
    }

    private var accountState by mutableStateOf<AccountBarState>(AccountBarState.Loading)
    private var accountCount = 0

    private fun startAccount() {
        rule.setContent { accountCount = rememberAccountRecoveries(accountState) }
        rule.waitForIdle()
    }

    private fun account(recoveries: Int = 0) = AccountBarState.Ready(AccountBar(HubAccount(1, "Scott", false, null), null), recoveries)

    @Test
    fun `an account that failed and loaded is one recovery`() {
        startAccount()

        accountState = AccountBarState.Absent
        rule.waitForIdle()
        accountState = account()
        rule.waitForIdle()

        assertEquals(1, accountCount)
    }

    @Test
    fun `a loaded account the bar read again after a tab failed counts each answer, though it never stopped drawing`() {
        startAccount()
        accountState = account()
        rule.waitForIdle()
        assertEquals(0, accountCount)

        accountState = account(recoveries = 1)
        rule.waitForIdle()
        accountState = account(recoveries = 2)
        rule.waitForIdle()

        assertEquals(2, accountCount)
    }
}
