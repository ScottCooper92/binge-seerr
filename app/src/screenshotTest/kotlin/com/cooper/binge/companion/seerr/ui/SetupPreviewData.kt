package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.seerr.SeerrVariant

internal const val PREVIEW_API_KEY = "MTc0NDE1NzQ0MjQyMzFhYzY0"

internal fun previewSetupServer(
    modes: List<SeerrSignInMode> = listOf(SeerrSignInMode.Jellyfin, SeerrSignInMode.Local, SeerrSignInMode.ApiKey),
    canResetPassword: Boolean = true,
) = SetupServer(
    baseUrl = "http://seerr.lan:5055",
    title = "Living room Jellyseerr",
    variant = SeerrVariant.Jellyseerr,
    versionLabel = "2.7.2",
    mediaServerName = "Attic Jellyfin",
    modes = modes,
    canResetPassword = canResetPassword,
    backdropUrl = null,
)
