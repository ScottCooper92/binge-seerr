package com.cooper.binge.companion.seerr.ui.users.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** The keys the server's user notification settings report from its own configuration and ignore in a save (#410, #3224). */
private val SERVER_OWNED = setOf("emailEnabled", "discordEnabled", "telegramEnabled", "webPushEnabled", "telegramBotUsername")

/**
 * The user's notification settings as the real server keeps them: a save stores what the user chooses, `notificationTypes` and the
 * values typed, and ignores the agents' own switches, which are the server's and keep their value. A later read answers with what
 * was stored, so a test sees a switch spring back as it does on a device. [initial] is the record as first read.
 */
class ServedUserNotificationSettings(
    private val seerr: ScriptedSeerr,
    private val userId: Int,
    initial: String,
) {
    @Volatile private var record: JsonObject = Json.parseToJsonElement(initial).jsonObject

    init {
        val path = "/api/v1/user/$userId/settings/notifications"
        seerr.serveFrom("GET $path") { record.toString() }
        seerr.serveFrom("POST $path") { request ->
            val sent = Json.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
            record = JsonObject(record + sent.filterKeys { it !in SERVER_OWNED })
            record.toString()
        }
    }

    /** The record as stored now. */
    fun stored(): JsonObject = record
}
