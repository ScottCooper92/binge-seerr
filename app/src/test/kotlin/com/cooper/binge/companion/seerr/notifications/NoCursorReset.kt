package com.cooper.binge.companion.seerr.notifications

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

/** A [CursorReset] with no store behind it, for a test that does not look at the shared cursors. */
internal object NoCursorReset : CursorReset {
    override suspend fun reset(signal: NotificationSignal) = Unit

    override suspend fun resetAll() = Unit
}

/** The prefs over [dataStore], resetting no shared cursor. */
internal fun testNotificationPrefs(dataStore: DataStore<Preferences>): NotificationPrefs = NotificationPrefs(dataStore, NoCursorReset)
