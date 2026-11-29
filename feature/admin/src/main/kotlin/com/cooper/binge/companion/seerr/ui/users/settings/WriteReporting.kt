package com.cooper.binge.companion.seerr.ui.users.settings

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.telemetry.operationFailed
import com.cooper.homelab.core.telemetry.Analytics

/**
 * Where a settings page's failed write is counted. [report] hears each failure once, before it is rethrown, and the editor still
 * classifies it as before.
 */
class WriteReporting(
    private val report: suspend (Throwable) -> Unit,
) {
    /** [write], reporting a failure once before it is rethrown. */
    fun <T> around(write: suspend (T) -> T): suspend (T) -> T =
        { draft ->
            attempt { write(draft) }
                .onFailure { report(it) }
                .getOrThrow()
        }
}

/**
 * Counts a page's failed write under [operation], one of this app's fixed names. What `operationFailed` leaves out (a dead session,
 * a network failure, a refusal the server meant) records nothing.
 */
fun WriteReporting(
    analytics: Analytics,
    connection: SeerrConnection,
    operation: String,
): WriteReporting = WriteReporting { failure -> analytics.operationFailed(operation, failure, connection) }
