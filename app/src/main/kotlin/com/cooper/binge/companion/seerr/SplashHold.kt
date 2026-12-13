package com.cooper.binge.companion.seerr

/**
 * Whether the splash stays up. It waits for the connection restore, which decides setup versus hub, and on a phone also for the
 * saved Discovery setting, so a user who turned it off never sees the Movies tab before Settings. [discoveryResolved] is null until
 * that setting has been read from the device, and settles on a value on every path, a failed read included. A television ignores
 * the setting, so it does not wait. Nothing here waits on the network.
 */
internal fun splashHeld(
    restoreSettled: Boolean,
    television: Boolean,
    discoveryResolved: Boolean?,
): Boolean = !restoreSettled || (!television && discoveryResolved == null)
