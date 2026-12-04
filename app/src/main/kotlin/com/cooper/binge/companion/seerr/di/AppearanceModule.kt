package com.cooper.binge.companion.seerr.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.cooper.binge.companion.seerr.appearance.SystemFontSetting
import com.cooper.binge.companion.seerr.appearance.systemFontPreference
import com.cooper.homelab.core.flags.BooleanPreference
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "seerr_appearance",
    corruptionHandler = corruptionHandler(),
)

/** How the app draws, as the device's own preferences. */
@Module
@InstallIn(SingletonComponent::class)
object AppearanceModule {
    @Provides
    @Singleton
    @SystemFontSetting
    fun systemFont(
        @ApplicationContext context: Context,
    ): BooleanPreference = systemFontPreference(context.appearanceDataStore)
}
