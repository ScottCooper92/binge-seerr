package com.cooper.binge.companion.seerr.seerr

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Where every Overseerr, Jellyseerr and Seerr server serves its own icon, with no sign-in. */
private const val SERVER_ICON_PATH = "android-chrome-192x192.png"

/**
 * The server's own icon, joined to this saved base address so a sub-path is kept (`https://host/seerr/` gives
 * `https://host/seerr/android-chrome-192x192.png`). Null for an address that is not one.
 */
fun String.toServerIconUrl(): String? = normaliseBaseUrl().toHttpUrlOrNull()?.resolve(SERVER_ICON_PATH)?.toString()
