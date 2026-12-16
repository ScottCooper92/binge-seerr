package com.cooper.binge.companion.seerr.telemetry

import com.cooper.homelab.core.foundation.LogField
import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.foundation.warn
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

private const val SIGN_IN_TAG = "SignIn"

/** Where nothing is written, for a caller that has no log to give. */
internal val NoLogger = Logger { _, _, _, _, _ -> }

/**
 * One failed attempt, for the Diagnostics log: the mode and the reason's name, and never an address, a user, a password or what the
 * server said. Written whatever the usage-data choice is, because this log never leaves the device by itself.
 */
internal fun Logger.logSignInFailed(
    mode: String,
    reason: SignInFailureReason,
) {
    warn(SIGN_IN_TAG, "sign-in failed", listOf(LogField.Text("mode", methodOf(mode)), LogField.Case("reason", reason)))
}
