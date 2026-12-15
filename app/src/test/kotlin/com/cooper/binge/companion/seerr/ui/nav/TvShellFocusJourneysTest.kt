package com.cooper.binge.companion.seerr.ui.nav

import android.view.KeyEvent
import com.cooper.binge.companion.seerr.R
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val SHOW = "Severance"
private const val SETTLE_MILLIS = 1_000L
private const val ONE_PAGE = """"pageInfo":{"pages":1,"results":1}"""
private const val OVERVIEW = "Work-life balance."

/** Only the title's page has it: the Requests page shows the same overview on its hero. */
private const val ON_TITLE_PAGE = "Add to watchlist"

/**
 * Focus on the real television shell's Requests and Issues tabs, which the design system's hub fixes gave back: `MainActivity`, `TvSeerrShell`
 * and `TvConnectedShell` with the app's own entries, view models and stores, under the remote's keys. OK on the tab focuses its first card,
 * Back from a title opened from Requests lands on its card, and Back on the bar from Requests goes to Movies with the Movies tab focused.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w960dp-h540dp-television-xhdpi")
class TvShellFocusJourneysTest {
    @get:Rule
    internal val host = RealTvHostRule(this)

    private val requests get() = host.string(AdminR.string.hub_section_requests)
    private val issues get() = host.string(AdminR.string.hub_section_issues)

    private fun serve() {
        host.startServer()
        host.seerr.serve("GET /api/v1/request/count", """{"total":1,"movie":0,"tv":1,"pending":0,"processing":1}""")
        host.seerr.serve(
            "GET /api/v1/request",
            """{$ONE_PAGE,"results":[{"id":11,"status":2,"createdAt":"2026-06-01T10:00:00.000Z",
               "requestedBy":{"id":7,"displayName":"scott"},"seasons":[{"seasonNumber":1,"status":3}],
               "media":{"id":900,"tmdbId":200,"mediaType":"tv","status":3}}]}""",
        )
        // A real server answers each filter with its own issues: the one open issue is on the Open row, and Resolved is empty.
        host.seerr.serveFrom("GET /api/v1/issue") { request ->
            if (request.url.queryParameter("filter") == "resolved") {
                """{"pageInfo":{"pages":1,"results":0},"results":[]}"""
            } else {
                """{$ONE_PAGE,"results":[{"id":31,"issueType":3,"status":1,"createdAt":"2026-06-01T10:00:00.000Z",
                   "createdBy":{"id":7,"displayName":"scott"},"media":{"id":900,"tmdbId":200,"mediaType":"tv"}}]}"""
            }
        }
        host.seerr.serve("GET /api/v1/issue/count", """{"total":1,"open":1,"closed":0}""")
        host.seerr.serve(
            "GET /api/v1/tv/200",
            """{"id":200,"name":"$SHOW","overview":"$OVERVIEW","firstAirDate":"2022-02-18",
               "seasons":[{"seasonNumber":1,"name":"Season 1","episodeCount":9}]}""",
        )
        // What the hub reads to say which tabs this account gets; an unanswered read leaves the bar waiting on it.
        host.seerr.serve("GET /api/v1/user/1", """{"id":1,"displayName":"Viewer","permissions":2,"requestCount":1}""")
        host.seerr.serve("GET /api/v1/user/1/quota", """{"movie":{"restricted":false},"tv":{"restricted":false}}""")
        host.seerr.serve("GET /api/v1/user", """{$ONE_PAGE,"results":[{"id":1,"displayName":"Viewer"}]}""")
        host.saveConnection()
        host.launch()
        host.awaitShowing(requests)
        // The server's answer on which tabs this account gets, which an Issues tab pressed before it does nothing.
        check(
            host.seerr.awaitCountHoldingTime("GET", "/api/v1/issue/count", moreThan = 0, timeoutMillis = 10_000),
        ) { "the counts were never read" }
        Thread.sleep(SETTLE_MILLIS)
    }

    @Test
    fun `OK on the Requests tab focuses its first card`() {
        serve()

        host.focusTab(requests)

        host.chooseTab(requests, SHOW)
    }

    @Test
    fun `OK on the Issues tab focuses its first card`() {
        serve()

        host.focusTab(issues)

        host.chooseTab(issues, SHOW)
    }

    @Test
    fun `Back from a title opened from Requests lands on its card`() {
        serve()
        host.focusTab(requests)
        host.chooseTab(requests, SHOW)

        host.press(KeyEvent.KEYCODE_DPAD_CENTER)
        host.awaitShowing(ON_TITLE_PAGE)
        host.pressBackUntilGone(ON_TITLE_PAGE)

        host.awaitFocusedOn(SHOW)
    }

    @Test
    fun `Back on the bar from Requests goes to Movies with the Movies tab focused`() {
        serve()
        host.focusTab(requests)
        host.chooseTab(requests, SHOW)
        host.press(KeyEvent.KEYCODE_DPAD_UP)
        host.awaitFocusedOn(requests)

        host.pressBack()

        host.awaitFocusedOn(host.string(R.string.shell_tab_movies))
    }
}
