package com.cooper.binge.companion.seerr.ui.settings

import androidx.lifecycle.ViewModel
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.homelab.core.flags.PreferenceGate
import com.cooper.homelab.core.telemetry.Analytics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Turns Discovery on from the empty Requests list, as This app's Discovery row does: the same preference through the same gate, and the same
 * analytics event. The write runs on the application's scope, because the tabs this brings back replace the screen that asked.
 */
@HiltViewModel
class DiscoveryOfferViewModel
    @Inject
    constructor(
        private val discoveryGate: PreferenceGate,
        private val analytics: Analytics,
        @ApplicationScope private val scope: CoroutineScope,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        fun turnOn() {
            analytics.event(AnalyticsEvents.DISCOVERY_CHANGED, mapOf(AnalyticsEvents.PARAM_ENABLED to true))
            scope.launch(dispatcher) { discoveryGate.setPreference(true) }
        }
    }
