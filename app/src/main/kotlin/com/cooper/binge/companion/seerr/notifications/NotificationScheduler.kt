package com.cooper.binge.companion.seerr.notifications

import kotlinx.coroutines.flow.Flow

/** Schedules or cancels the periodic poll, and says when it next runs; seamed so the planner and the settings screen are tested against a fake. */
interface NotificationScheduler {
    /** Runs the poll about every [intervalMinutes], or moves a poll already scheduled to that interval. Android may run it less often. */
    fun schedule(intervalMinutes: Int)

    fun cancel()

    /** When the next run is due, or null while nothing is scheduled. */
    fun nextRunMillis(): Flow<Long?>
}
