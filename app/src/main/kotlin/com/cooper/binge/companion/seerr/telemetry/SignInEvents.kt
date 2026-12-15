package com.cooper.binge.companion.seerr.telemetry

import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.SharedAnalyticsEvents

/** The method is the mode's name, or the shared demo name for Try the demo. Never an address, a host or a user. */
private fun methodOf(mode: String): String = if (mode == "demo") SharedAnalyticsEvents.METHOD_DEMO else mode

/** One signed-in attempt, as the shared library's `sign_in`. */
internal fun Analytics.reportSignIn(mode: String) {
    event(SharedAnalyticsEvents.SIGN_IN, mapOf(SharedAnalyticsEvents.PARAM_METHOD to methodOf(mode)))
}

/** One failed attempt, as the shared library's `sign_in_failed` with the fixed name of why. */
internal fun Analytics.reportSignInFailed(
    mode: String,
    reason: SignInFailureReason,
) {
    event(
        SharedAnalyticsEvents.SIGN_IN_FAILED,
        mapOf(SharedAnalyticsEvents.PARAM_METHOD to methodOf(mode), SharedAnalyticsEvents.PARAM_REASON to reason.wire),
    )
}
