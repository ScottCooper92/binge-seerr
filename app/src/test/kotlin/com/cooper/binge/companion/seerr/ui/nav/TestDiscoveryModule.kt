package com.cooper.binge.companion.seerr.ui.nav

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.binge.companion.seerr.di.DiscoveryModule
import com.cooper.binge.companion.seerr.flags.UserPreferenceGate
import com.cooper.binge.companion.seerr.flags.discoveryPreference
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.homelab.core.flags.PreferenceGate
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.inject.Singleton

/**
 * The real [UserPreferenceGate] and the real preference, kept in a file of its own and started at [NavHostActivity.discoveryEnabled] as
 * the test set it before the first read, so a journey flips it through the screens as a user does.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DiscoveryModule::class])
object TestDiscoveryModule {
    @Provides
    @Singleton
    fun discoveryGate(
        @ApplicationScope scope: CoroutineScope,
    ): PreferenceGate {
        val file = File.createTempFile("discovery", ".preferences_pb").also { it.delete() }
        val prefs = discoveryPreference(PreferenceDataStoreFactory.create(scope = scope) { file })
        runBlocking { prefs.set(NavHostActivity.discoveryEnabled) }
        return UserPreferenceGate(prefs.value, prefs::set, scope)
    }
}
