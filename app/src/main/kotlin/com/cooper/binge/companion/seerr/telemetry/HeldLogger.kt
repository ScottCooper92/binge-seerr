package com.cooper.binge.companion.seerr.telemetry

import com.cooper.homelab.core.foundation.LogField
import com.cooper.homelab.core.foundation.LogLevel
import com.cooper.homelab.core.foundation.Logger

/**
 * The app's [Logger] until the log's redactor has been told what the saved connection holds. The saved-server and credential stores
 * log while they are being read, which is before the redactor knows the address and the secret they are reading, and the redactor
 * is the second line of defence for exactly those. So an entry made in that window is held in memory, as the call made it, and is
 * handed to [target] when [release] is called, in order. Nothing is stored, forwarded to Logcat or shown until then.
 *
 * At most [capacity] entries are held, the oldest dropped first, the same as the log itself. After [release] it passes every entry
 * straight through. Held entries are stamped when they are released, which is a moment after they were made.
 */
class HeldLogger(
    private val target: Logger,
    private val capacity: Int = DEFAULT_CAPACITY,
) : Logger {
    private class Held(
        val level: LogLevel,
        val tag: String,
        val event: String,
        val fields: List<LogField>,
        val error: Throwable?,
    )

    private val lock = Any()
    private var held: ArrayDeque<Held>? = ArrayDeque()

    override fun log(
        level: LogLevel,
        tag: String,
        event: String,
        fields: List<LogField>,
        error: Throwable?,
    ) {
        synchronized(lock) {
            val pending = held
            if (pending != null) {
                pending.addLast(Held(level, tag, event, fields, error))
                if (pending.size > capacity) pending.removeFirst()
                return
            }
        }
        target.log(level, tag, event, fields, error)
    }

    /** Hands what was held to the log, in order, and passes everything after it straight through. Calling it again does nothing. */
    fun release() {
        synchronized(lock) {
            val pending = held ?: return
            held = null
            pending.forEach { target.log(it.level, it.tag, it.event, it.fields, it.error) }
        }
    }

    private companion object {
        const val DEFAULT_CAPACITY = 500
    }
}
