package com.cooper.binge.companion.seerr

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.cooper.binge.companion.seerr.auth.ConnectionRestore
import com.cooper.binge.companion.seerr.di.RedactionStart
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.notifications.NotificationPlanning
import com.cooper.binge.companion.seerr.telemetry.ConnectionHealthLog
import com.cooper.homelab.core.flags.FeatureFlags
import com.cooper.homelab.core.review.ReviewPrompt
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.CrashReportingSwitch
import com.cooper.homelab.core.tip.TipBilling
import com.cooper.homelab.core.tip.settleAtStart
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The object graph is Hilt's, assembled from [com.cooper.binge.companion.seerr.di.SeerrModule].
 * A companion this size did not earn a DI framework; a client that manages the server it connects
 * to (#26) does, and the screens it inherits from Binge are shaped for one. WorkManager takes its
 * workers from the same graph, and the notification poll is planned from here for the app's life.
 */
@HiltAndroidApp
class SeerrApp :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var planner: NotificationPlanning

    /** Started first: it tells the log's redactor what the saved connection holds, and the log takes what was held for it. */
    @Inject
    lateinit var redactionStart: RedactionStart

    @Inject
    lateinit var connectionHealthLog: ConnectionHealthLog

    @Inject
    lateinit var connectionRestore: ConnectionRestore

    @Inject
    lateinit var crashReporting: CrashReportingSwitch

    /** Injected so it is built at start: building it is what registers it with the consent gate. */
    @Inject
    lateinit var analytics: Analytics

    /** Injected so it is built at start, and fetched once here because the exported Service can start this process alone. */
    @Inject
    lateinit var featureFlags: FeatureFlags

    /** Injected so it is built at start, which is when the first launch is stamped. */
    @Inject
    lateinit var reviewPrompt: ReviewPrompt

    /** Settled at start: a tip that was paid for after the app last ran is consumed before Play refunds it. */
    @Inject
    lateinit var tipBilling: TipBilling

    @Inject
    @field:ApplicationScope
    lateinit var scope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        redactionStart.start()
        connectionHealthLog.start()
        crashReporting.start()
        connectionRestore.start()
        planner.start()
        reviewPrompt.start()
        scope.launch { featureFlags.refresh() }
        tipBilling.settleAtStart(scope)
    }
}
