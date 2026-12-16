package com.cooper.binge.companion.seerr.ui.search

import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrPublicSettings
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.homelab.core.foundation.UiText
import com.cooper.homelab.core.presentation.search.searchSettings
import com.cooper.homelab.core.uiandroid.resolve
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** Every setting named in #3272, typed as the page shows it, finds the setting or the page that holds it, in English and in Spanish. */
@RunWith(RobolectricTestRunner::class)
class SettingsFindsNamesTest {
    private val jellyfin = SeerrServerProfile(SeerrVariant.Seerr, settings = SeerrPublicSettings(mediaServerType = 2))
    private val admin = SearchAccess(1, isAdmin = true, profile = jellyfin)

    private val context get() = RuntimeEnvironment.getApplication()

    private fun text(text: UiText) = text.resolve(context)

    private fun found(name: String) = searchSettings(name, sharedSettingsIndex(context.resources), { it.target.available(admin) }, ::text)

    private fun names(): List<String> {
        val r = context.resources
        return listOf(
            R.string.settings_edit_connection,
            R.string.settings_discovery,
            R.string.settings_notifications_poll,
            R.string.settings_signal_pending,
            R.string.settings_signal_issues,
            R.string.settings_signal_available,
            R.string.settings_signal_approved,
            R.string.settings_signal_declined,
            AdminR.string.server_settings_hide_blocklisted,
            AdminR.string.server_settings_blocklist_region,
            AdminR.string.server_settings_blocklist_language,
            AdminR.string.server_settings_blocklist_limit,
            AdminR.string.server_settings_version_check,
            AdminR.string.server_settings_rules,
            AdminR.string.request_root_folder,
            AdminR.string.server_settings_dvr_default,
            AdminR.string.server_settings_dvr_season_folders,
            AdminR.string.server_settings_dvr_minimum_availability,
            AdminR.string.server_settings_agent_tags,
            AdminR.string.server_settings_scan,
            AdminR.string.server_settings_forgot_password_url,
            AdminR.string.server_settings_external_host,
            AdminR.string.server_settings_dns_cache,
            AdminR.string.server_settings_api_timeout,
            AdminR.string.server_settings_force_ipv4,
            AdminR.string.server_settings_proxy,
            AdminR.string.server_settings_proxy_bypass,
            AdminR.string.user_settings_watchlist_movies,
            AdminR.string.user_settings_watchlist_tv,
            AdminR.string.server_settings_streaming_region,
            AdminR.string.user_settings_quotas,
        ).map(r::getString) +
            listOf(AdminR.string.server_settings_media_server_login, AdminR.string.server_settings_new_media_server_login)
                .map { r.getString(it, "Jellyfin") }
    }

    private fun assertAllFound() {
        val missing = names().filter { found(it).isEmpty() }
        assertEquals("names the search does not find", emptyList<String>(), missing)
    }

    @Test
    fun `every name finds a setting or its page in English`() = assertAllFound()

    @Test
    @Config(qualifiers = "es")
    fun `every name finds a setting or its page in Spanish`() = assertAllFound()
}
