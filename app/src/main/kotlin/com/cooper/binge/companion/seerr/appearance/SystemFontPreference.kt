package com.cooper.binge.companion.seerr.appearance

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.cooper.homelab.core.flags.BooleanPreference
import javax.inject.Qualifier

/** Whether the user wants their device's font in place of the app's, among the app's other [BooleanPreference]s. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class SystemFontSetting

/** The name this choice is stored under. A different one would lose what users chose. */
internal const val SYSTEM_FONT_KEY = "use_system_font"

/** Whether every phone screen draws in the device's font: off until the user turns it on, so a first run reads in the app's own. */
fun systemFontPreference(dataStore: DataStore<Preferences>): BooleanPreference =
    BooleanPreference(dataStore, SYSTEM_FONT_KEY, default = false)
