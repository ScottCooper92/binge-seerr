package com.cooper.binge.companion.seerr.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A settings row the search cannot find is a setting nobody can look up by name. Every row a page builds carries a [SettingRows] key
 * (and the entry test holds that every key has an entry), or its words are in its page's keywords, or it is named here with the reason.
 * A new row with none of the three fails this test. The rows are read from the screens' sources, as the key test reads them.
 */
class SettingsRowCoverageTest {
    private class Page(
        val files: List<String>,
        val keywords: String,
    )

    private val pages =
        listOf(
            Page(listOf("settings/server/ServerGeneralScreen.kt", "settings/server/GeneralBlocklistGroup.kt"), "search_kw_general"),
            Page(listOf("settings/server/NetworkScreen.kt"), "search_kw_network"),
            Page(listOf("settings/server/ServerUsersScreen.kt"), "search_kw_users"),
            Page(listOf("settings/server/MetadataScreen.kt"), "search_kw_metadata"),
            Page(listOf("settings/server/MediaServerScreen.kt"), "search_kw_media_server"),
            Page(listOf("settings/server/ServicesScreen.kt"), "search_kw_services"),
            Page(listOf("users/settings/GeneralSettingsScreen.kt"), "search_kw_account"),
            Page(listOf("users/settings/NotificationsSettingsScreen.kt"), "search_kw_notifications"),
            Page(listOf("settings/AppSettingsRows.kt", "settings/NotificationSettingsRows.kt"), "search_kw_this_app"),
        )

    /** Rows with no key whose name is in their page's keywords, because the server's reply or the viewer's state decides whether they show. */
    private val worded =
        mapOf(
            "server_settings_hide_blocklisted" to "search_kw_general",
            "server_settings_version_check" to "search_kw_general",
            "server_settings_blocklist_region" to "search_kw_general",
            "server_settings_blocklist_language" to "search_kw_general",
            "server_settings_blocklist_limit" to "search_kw_general",
            "server_settings_force_ipv4" to "search_kw_network",
            "server_settings_api_timeout" to "search_kw_network",
            "server_settings_dns_cache_enabled" to "search_kw_network",
            "server_settings_proxy_enabled" to "search_kw_network",
            "server_settings_proxy_bypass" to "search_kw_network",
            "server_settings_media_server_login" to "search_kw_users",
            "user_settings_watchlist_movies" to "search_kw_account",
            "user_settings_watchlist_tv" to "search_kw_account",
            "settings_discovery" to "search_kw_this_app",
            "settings_notifications_poll" to "search_kw_this_app",
        )

    /** Rows with no key and no words of their own, each with why. */
    private val exceptions =
        mapOf(
            "server_settings_blocklist_tags" to "opens the blocklisted tags page, which has its own entry",
            "server_settings_dns_min_ttl" to "hangs from the DNS cache switch, whose words the page carries",
            "server_settings_dns_max_ttl" to "hangs from the DNS cache switch, whose words the page carries",
            "server_settings_proxy_bypass_local" to "hangs from the outbound proxy switch, whose words the page carries",
            "server_settings_host" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_port" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_use_ssl" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_agent_username" to "a field of the outbound proxy, whose words the page carries",
            "server_settings_agent_password" to "a field of the outbound proxy, whose words the page carries",
            "server_settings_limit_window" to "hangs from a request limit, which has its own entry",
            "server_settings_metadata_not_tested" to "a read-out on the page, not a setting",
            "server_settings_tautulli_open" to "opens the Tautulli page, which has its own entry",
            "server_settings_plex_server" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_api_key" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_url_base" to "a connection field, edited with the rest of the connection and found by the page's name",
            "server_settings_libraries_sync" to "an action on the page, not a setting",
            "server_settings_dvr_add" to "an action on the page, not a setting",
            "server_settings_rule_add" to "an action on the page, not a setting",
            "user_settings_quota_default" to "the quota override switch, found by its group's name, which the page's words carry",
            "user_settings_discord_add" to "a row of the agent's own group, found through the agent's entry",
            "settings_binge_preferences" to "opens Binge, which is not a setting of this app",
            "settings_notifications_forwarded" to "a note that Binge shows the notices, not a setting",
            "server_settings_secret_set" to "text a row shows as its value, which the scan reads after the call that holds it",
            "hub_quota_unlimited" to "text a row shows as its value, which the scan reads after the call that holds it",
        )

    private val builders =
        Regex(
            "(?<!fun )\\b(editorToggle|textSettingItem|regionSettingItem|languageSettingItem|keywordSettingItem|bingeNumberItem|" +
                "limitRows|displayLanguageSettingItem|ListItem)\\(",
        )

    /** The label of each builder call in [source] and whether the call, up to the next one, carries a [SettingRows] key. */
    private fun rows(source: String): List<Pair<String?, Boolean>> {
        val starts = builders.findAll(source).map { it.range.first }.toList()
        return starts.mapIndexed { index, start ->
            val functionEnd = Regex("\\n(?:@Composable\\n)?(?:private |internal )?fun ").find(source, start)?.range?.first ?: source.length
            val end = minOf(starts.getOrNull(index + 1) ?: source.length, functionEnd)
            val text = source.substring(start, end)
            Regex("string\\.(\\w+)").find(text)?.groupValues?.get(1) to text.contains("SettingRows.")
        }
    }

    private fun strings(path: String): Map<String, String> =
        Regex("<string name=\"(\\w+)\"[^>]*>(.*?)</string>").findAll(File(path).readText()).associate {
            it.groupValues[1] to
                it.groupValues[2]
        }

    private val adminStrings = strings("../feature/admin/src/main/res/values/strings.xml") + strings("src/main/res/values/strings.xml")

    private fun words(text: String) =
        text
            .replace(Regex("%\\d\\$\\w"), " ")
            .lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotBlank() }
            .toSet()

    private fun scanned(): Map<String, Page> =
        pages
            .flatMap { page -> page.files.flatMap { file -> rows(uiSource(file).readText()).map { it to page } } }
            .filter { (row, _) -> row.first != null && !row.second }
            .associate { (row, page) -> row.first!! to page }

    @Test
    fun `every row a settings page builds has a key, its words in the page's keywords, or a reason it has neither`() {
        val unaccounted = scanned().keys - worded.keys - exceptions.keys
        assertEquals("rows with no key, no words and no reason: give each a SettingRows key and an entry", emptySet<String>(), unaccounted)
    }

    @Test
    fun `a row named as worded has its words in the keywords of its page, and the lists name no row that has a key or is gone`() {
        val rows = scanned()
        worded.forEach { (label, keywords) ->
            val text = words(adminStrings.getValue(label))
            val given = words(adminStrings.getValue(keywords))
            assertTrue("$label is not in $keywords: ${text - given}", given.containsAll(text))
        }
        assertEquals("named here and no longer an unkeyed row", emptySet<String>(), (worded.keys + exceptions.keys) - rows.keys)
    }
}

/** A screen's source under `ui/`, wherever its module keeps it. */
private fun uiSource(relative: String): File =
    listOf("src/main", "../feature/admin/src/main")
        .map { File("$it/kotlin/com/cooper/binge/companion/seerr/ui/$relative") }
        .first { it.exists() }
