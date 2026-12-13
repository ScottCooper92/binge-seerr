package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.binge.designsystem.testing.assertSkeletonReservesGeometry
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.layout.TvLayoutAnchors
import com.binge.designsystem.tv.nav.LocalTvHostedAsOverlay
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvProfilePage
import com.binge.designsystem.tv.testing.LeanbackRule
import com.binge.designsystem.tv.testing.MainThreadImageLoaderRule
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.ui.tv.requests.KEY_MY_REQUESTS
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The account page's loading state holds what the loaded header fills, for an account with the usual header: three lines under the name,
 * a meter for each type, three counts and Your settings. A header with more of a part grows when it loads, which the design system's page allows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TvAccountSkeletonGeometryTest {
    @get:Rule
    val rule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val imageLoaderRule = MainThreadImageLoaderRule()

    @get:Rule
    val leanback = LeanbackRule()

    /** One row of plain cards, as the design system's own geometry test has: the rows below the first are off the screen and a lazy page leaves them out. */
    private fun oneRow() =
        TvAccountRows(
            requests =
                TvHubRow(
                    KEY_MY_REQUESTS,
                    "Your requests",
                    List(3) { TvHubItem("request$it", "Title $it", null, null) },
                    loops = false,
                ),
            watchlist = null,
            recentlyWatched = null,
        )

    @Composable
    private fun Page(resolved: Boolean) {
        val state = if (resolved) TvAccountState.Ready(previewAccountView()) else TvAccountState.Loading
        CompositionLocalProvider(LocalTvHostedAsOverlay provides true) {
            BingeTvTheme(reduceMotion = true) {
                TvProfilePage(
                    state = state.toProfileState(oneRow(), TvAccountActions(onOpenSettings = {}, onRetry = {})),
                    closer = rememberTvOverlayCloser(restoreTo = null) {},
                    onItemClick = { _, _, _ -> },
                    extras = { null },
                    onNeedExtras = {},
                )
            }
        }
    }

    @Test
    fun theSkeletonHoldsTheHeadersPartsWhereTheLoadedPageDrawsThem() =
        rule.assertSkeletonReservesGeometry(
            anchors =
                listOf(
                    TvLayoutAnchors.entry(TvLayoutAnchors.HERO_KEY),
                    TvLayoutAnchors.entry("profile-avatar"),
                    TvLayoutAnchors.entry("profile-copy"),
                    TvLayoutAnchors.entry("profile-meters"),
                    TvLayoutAnchors.entry("profile-stats"),
                    TvLayoutAnchors.entry("profile-actions"),
                ),
            checkStartEdge = true,
            checkSize = true,
        ) { resolved -> Page(resolved) }
}
