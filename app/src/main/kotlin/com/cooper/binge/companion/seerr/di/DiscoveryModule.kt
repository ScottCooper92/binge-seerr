package com.cooper.binge.companion.seerr.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.cooper.binge.companion.seerr.flags.UserPreferenceGate
import com.cooper.binge.companion.seerr.flags.discoveryPreference
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.homelab.core.flags.PreferenceGate
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

private val Context.discoveryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "seerr_discovery",
    corruptionHandler = corruptionHandler(),
)

/**
 * Discovery is the user's own preference, held by a gate that every reader goes through.
 * Its own module, so a journey can swap it.
 */
@Module
@InstallIn(SingletonComponent::class)
object DiscoveryModule {
    @Provides
    @Singleton
    fun discoveryGate(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
    ): PreferenceGate {
        val prefs = discoveryPreference(context.discoveryDataStore)
        return UserPreferenceGate(prefs.value, prefs::set, scope)
    }
}
