package com.cooper.binge.companion.seerr.flags

import com.cooper.homelab.core.flags.PreferenceGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Discovery is always offered, so the gate is the user's own choice alone: [preference], written by [store]. [scope] holds the
 * value, so it is started at once and read from the first moment. Until the preference has been read, [resolved] is null and
 * [fallback] is on. A read that fails settles [resolved] on [fallback] too, so it is never left null. The phone's splash waits
 * for it to have a value, and the television, which ignores the setting, does not.
 */
class UserPreferenceGate(
    override val preference: Flow<Boolean>,
    private val store: suspend (Boolean) -> Unit,
    scope: CoroutineScope,
) : PreferenceGate {
    override val offered: Flow<Boolean> = flowOf(true)
    override val fallback: Boolean = true
    override val resolved: StateFlow<Boolean?> =
        preference
            .map<Boolean, Boolean?> { it }
            // A preference that cannot be read settles on the fallback, so the splash waiting on it always clears.
            .catch { emit(fallback) }
            .stateIn(scope, SharingStarted.Eagerly, null)

    override suspend fun setPreference(enabled: Boolean): Unit = store(enabled)
}
