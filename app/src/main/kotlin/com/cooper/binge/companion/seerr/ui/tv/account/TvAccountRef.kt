package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The signed-in user's own page the television opens, and the route of that page on the overlay stack: their header, quota and rows. */
@Serializable
internal data class TvAccountRef(
    val userId: Int,
) : NavKey
