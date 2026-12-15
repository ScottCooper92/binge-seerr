package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrLinkJellyfinBody
import com.cooper.binge.companion.seerr.seerr.SeerrLinkQuickConnectBody
import com.cooper.binge.companion.seerr.seerr.SeerrUserDto
import com.cooper.homelab.core.server.demo.DemoAnswer
import com.cooper.homelab.core.server.demo.DemoRoute
import com.cooper.homelab.core.server.demo.route

private const val PERMISSION_ADMIN_BIT = 2
private const val LOCAL_USER_TYPE = 2
private const val JELLYFIN_USER_TYPE = 3
private const val PRIMARY_ADMIN = 1
private const val HTTP_NO_CONTENT = 204
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_UNPROCESSABLE = 422
private const val HTTP_SERVER_ERROR = 500

private val linkedNoContent = DemoAnswer(HTTP_NO_CONTENT, "")
private val viewDenied = message(HTTP_FORBIDDEN, "You do not have permission to view this user's settings.")
private val alreadyLinked = message(HTTP_UNPROCESSABLE, "The specified account is already linked to a Seerr user")

/**
 * `user/{id}/settings/linked-accounts`: what the server answers on a Jellyfin server, which the demo is, in its own order of checks.
 * A link writes the account onto the user and an unlink clears it, so the next read of the user shows either; [DemoModel.reset] restores the
 * seed. The server refuses Plex outright on a Jellyfin server, and the page does not offer it there.
 */
internal fun DemoData.linkedAccountRoutes(): List<DemoRoute> =
    listOf(
        route("POST", "user", "{}", "settings", "linked-accounts", "plex") { _, _ -> plexDisabled },
        route("DELETE", "user", "{}", "settings", "linked-accounts", "plex") { _, _ -> plexDisabled },
        route("POST", "user", "{}", "settings", "linked-accounts", "jellyfin") { call, (id) ->
            ownProfile(id) { linkJellyfin(it, call.body) }
        },
        route("POST", "user", "{}", "settings", "linked-accounts", "jellyfin", "quickconnect") { call, (id) ->
            ownProfile(id) { linkQuickConnect(it, call.body) }
        },
        route("DELETE", "user", "{}", "settings", "linked-accounts", "jellyfin") { _, (id) -> unlinkJellyfin(id) },
    )

private val plexDisabled = message(HTTP_SERVER_ERROR, "Plex login is disabled")

private fun DemoData.caller(): SeerrUserDto = users.first { it.id == DEMO_USER_ID }

/** Linking is the signed-in user's own business; the server answers any other id with a 403. */
private fun DemoData.ownProfile(
    id: String,
    block: (SeerrUserDto) -> DemoAnswer,
): DemoAnswer = if (id.toIntOrNull() == DEMO_USER_ID) block(caller()) else viewDenied

private fun DemoData.linkJellyfin(
    user: SeerrUserDto,
    body: String,
): DemoAnswer {
    val asked = demoJson.decodeFromString<SeerrLinkJellyfinBody>(body)
    // The demo has no Jellyfin to check a password against, so it takes any pair and refuses an empty one as Jellyfin would.
    if (asked.username.isBlank() || asked.password.isBlank()) return DemoAnswer(HTTP_UNAUTHORIZED, """{"code":"INVALID_CREDENTIALS"}""")
    if (users.any { it.jellyfinUsername == asked.username }) return alreadyLinked
    return link(user, jellyfinId = "demo-${asked.username.lowercase()}", name = asked.username)
}

private fun DemoData.linkQuickConnect(
    user: SeerrUserDto,
    body: String,
): DemoAnswer {
    val secret = demoJson.decodeFromString<SeerrLinkQuickConnectBody>(body).secret
    if (secret.isBlank()) return message(HTTP_BAD_REQUEST, "Invalid secret format")
    val name = user.displayName ?: user.username ?: "demo"
    if (users.any { it.jellyfinUserId == "demo-quick-connect" }) return alreadyLinked
    return link(user, jellyfinId = "demo-quick-connect", name = name)
}

private fun DemoData.link(
    user: SeerrUserDto,
    jellyfinId: String,
    name: String,
): DemoAnswer {
    if (users.any { it.jellyfinUserId == jellyfinId }) return alreadyLinked
    users[users.indexOf(user)] = user.copy(userType = JELLYFIN_USER_TYPE, jellyfinUserId = jellyfinId, jellyfinUsername = name)
    return linkedNoContent
}

/** In the server's order: no such user, the primary administrator, who may change whom, then a user with no email to fall back on. */
private fun DemoData.unlinkJellyfin(id: String): DemoAnswer {
    val user = users.firstOrNull { it.id == id.toIntOrNull() }
    val caller = caller()
    return when {
        caller.permissions?.and(PERMISSION_ADMIN_BIT) == 0 && caller.id != user?.id -> viewDenied
        user == null -> message(HTTP_NOT_FOUND, "User not found.")
        user.id == PRIMARY_ADMIN ->
            message(HTTP_BAD_REQUEST, "Cannot unlink media server accounts for the primary administrator.")
        user.email.isNullOrBlank() -> message(HTTP_BAD_REQUEST, "User does not have a local email or password set.")
        else -> {
            users[users.indexOf(user)] =
                user.copy(userType = LOCAL_USER_TYPE, jellyfinUserId = null, jellyfinUsername = null)
            linkedNoContent
        }
    }
}
