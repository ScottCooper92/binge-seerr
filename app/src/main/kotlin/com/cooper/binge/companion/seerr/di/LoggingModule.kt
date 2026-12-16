package com.cooper.binge.companion.seerr.di

import android.util.Log
import com.cooper.binge.companion.seerr.BuildConfig
import com.cooper.binge.companion.seerr.auth.CredentialStore
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.telemetry.HeldLogger
import com.cooper.binge.companion.seerr.telemetry.followCredentials
import com.cooper.homelab.core.diagnostics.LogcatLogger
import com.cooper.homelab.core.diagnostics.Redactor
import com.cooper.homelab.core.diagnostics.RingLog
import com.cooper.homelab.core.foundation.Clock
import com.cooper.homelab.core.foundation.Logger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject
import javax.inject.Singleton

private const val REDACTOR_TAG = "Redactor"

/** The frames kept in a logged throwable: this app's own and the shared library's. The library holds no default. */
internal val OWN_PACKAGES = listOf("com.cooper.binge.", "com.cooper.homelab.")

/**
 * The shared [Logger]: an in-memory [RingLog] that the Diagnostics page reads. Nothing is written to disk. A debug build also
 * forwards each redacted entry to Logcat, and says so when the redactor had to replace something (a call site is wrong then).
 */
@Module
@InstallIn(SingletonComponent::class)
object LoggingModule {
    /**
     * Built with nothing behind it. It learns the saved connection from [RedactionStart], after the stores that read the connection
     * have their logger, so the log, the stores and the redactor are not a cycle. What is logged before it knows is held by [heldLogger].
     */
    @Provides
    @Singleton
    fun redactor(): Redactor =
        Redactor(onRedaction = { if (BuildConfig.DEBUG) Log.w(REDACTOR_TAG, "A log entry held a registered literal") })

    @Provides
    @Singleton
    fun ringLog(redactor: Redactor): RingLog =
        RingLog(
            clock = Clock.system(),
            redactor = redactor,
            // One saved server: no entry carries a server field today, so there is no order to label.
            serverOrder = { emptyList() },
            forward = LogcatLogger().takeIf { BuildConfig.DEBUG },
            ownPackages = OWN_PACKAGES,
        )

    @Provides
    @Singleton
    fun heldLogger(ring: RingLog): HeldLogger = HeldLogger(ring)

    @Provides
    @Singleton
    fun logger(held: HeldLogger): Logger = held
}

/**
 * Tells the log's [Redactor] what the saved connection holds, then lets the log take what was held for it ([HeldLogger]). Started
 * first in the application's `onCreate`.
 */
class RedactionStart
    @Inject
    constructor(
        private val redactor: Redactor,
        private val store: CredentialStore,
        private val held: HeldLogger,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        fun start() {
            redactor.followCredentials(store.credentials, scope, onSettled = held::release)
        }
    }
