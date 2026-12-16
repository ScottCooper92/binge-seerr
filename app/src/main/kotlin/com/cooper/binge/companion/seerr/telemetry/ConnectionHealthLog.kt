package com.cooper.binge.companion.seerr.telemetry

import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.homelab.core.foundation.LogField
import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.foundation.info
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "ConnectionHealth"

/**
 * Writes one entry to the Diagnostics log each time the saved server's health changes: it stops answering, answers again, refuses the
 * credentials, and so on. One per change, not one per check, and only the state's name: never the server or the user.
 */
class ConnectionHealthLog
    @Inject
    constructor(
        private val connection: SeerrConnection,
        private val logger: Logger,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        fun start() {
            scope.launch {
                connection.health.distinctUntilChanged().collect { state ->
                    logger.info(TAG, "the connection changed state", listOf(LogField.Case("state", state)))
                }
            }
        }
    }
