package com.cooper.binge.companion.seerr.notifications

import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.foundation.ServerId
import com.cooper.homelab.core.notifications.Feed
import com.cooper.homelab.core.notifications.FeedCursorStore
import com.cooper.homelab.core.notifications.FeedRunner
import com.cooper.homelab.core.notifications.LongCursorCodec
import com.cooper.homelab.core.notifications.FeedRead as SharedFeedRead

/**
 * The poll's cursor feeds, the signals that read "what is newer than the last id I saw": fetch, announce, advance. [SharedCursorFeeds]
 * keeps the cursors in the shared library's per-server store.
 */
interface CursorFeeds {
    /**
     * Checks one feed. A seed run takes the separate [seed] read, which titles nothing because it announces nothing; an empty
     * feed seeds to 0, a real cursor, so the first row to arrive is announced rather than seeding again. After that the cursor
     * follows the newest **raw** id the server offered, not the newest announced row, so a row titling drops cannot hold it back.
     * A failed read leaves the cursor where it was, so the next run catches up.
     */
    suspend fun <T> check(
        signal: NotificationSignal,
        userId: Int,
        seed: suspend () -> Int,
        fetch: suspend (sinceId: Int) -> FeedRead<T>,
        notify: suspend (List<T>) -> Unit,
    ): CheckResult
}

/**
 * The cursors in the shared library's per-server store, run by its [FeedRunner]. A signal with no cursor yet seeds, announcing nothing,
 * so the first row to arrive afterwards is announced.
 */
class SharedCursorFeeds(
    private val store: FeedCursorStore,
    private val server: suspend () -> ServerId,
    private val pollUser: PollUserStore,
    private val logger: Logger,
) : CursorFeeds {
    override suspend fun <T> check(
        signal: NotificationSignal,
        userId: Int,
        seed: suspend () -> Int,
        fetch: suspend (sinceId: Int) -> FeedRead<T>,
        notify: suspend (List<T>) -> Unit,
    ): CheckResult {
        val serverId = server()
        pollUser.set(userId.toString())
        val feed =
            object : Feed<T, Long> {
                override val signal: String = signal.key

                override suspend fun seed(): Long = seed().toLong()

                override suspend fun fetchSince(cursor: Long): SharedFeedRead<T, Long> {
                    val read = fetch(cursor.toInt())
                    return SharedFeedRead(read.rows, read.newestId.toLong())
                }

                override suspend fun announce(rows: List<T>) = notify(rows)
            }
        val runner = FeedRunner(feed, LongCursorCodec, store, serverId, userId.toString(), { it.toResult().toShared() }, logger)
        return runner.run().toSeerr()
    }
}
