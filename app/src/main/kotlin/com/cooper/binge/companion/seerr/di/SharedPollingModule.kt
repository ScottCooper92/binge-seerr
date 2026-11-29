package com.cooper.binge.companion.seerr.di

import android.content.Context
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.auth.ServerIdentity
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.notifications.CursorFeeds
import com.cooper.binge.companion.seerr.notifications.CursorReset
import com.cooper.binge.companion.seerr.notifications.FEED_CURSOR_KEY_PREFIX
import com.cooper.binge.companion.seerr.notifications.NOTIFICATION_WORK_NAME
import com.cooper.binge.companion.seerr.notifications.NotificationPlanning
import com.cooper.binge.companion.seerr.notifications.NotificationPoll
import com.cooper.binge.companion.seerr.notifications.NotificationPrefs
import com.cooper.binge.companion.seerr.notifications.NotificationScheduler
import com.cooper.binge.companion.seerr.notifications.NotificationWorker
import com.cooper.binge.companion.seerr.notifications.NotificationsChecker
import com.cooper.binge.companion.seerr.notifications.PollUserStore
import com.cooper.binge.companion.seerr.notifications.PrefsPollPauseStore
import com.cooper.binge.companion.seerr.notifications.SeerrNotifier
import com.cooper.binge.companion.seerr.notifications.SeerrPollNotifier
import com.cooper.binge.companion.seerr.notifications.SharedCursorFeeds
import com.cooper.binge.companion.seerr.notifications.SharedCursorReset
import com.cooper.binge.companion.seerr.notifications.SharedNotificationPoll
import com.cooper.binge.companion.seerr.notifications.SharedNotificationScheduler
import com.cooper.binge.companion.seerr.notifications.SharedPlanning
import com.cooper.binge.companion.seerr.notifications.anyPollable
import com.cooper.binge.companion.seerr.notifications.forPoll
import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.notifications.DataStoreFeedCursorStore
import com.cooper.homelab.core.notifications.FeedCursorStore
import com.cooper.homelab.core.notifications.WorkManagerPollScheduler
import com.cooper.homelab.core.telemetry.CrashBreadcrumbs
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton
import com.cooper.homelab.core.notifications.PollReactor as SharedPollReactor

/**
 * The notification poll: the shared library's reactor, planner, scheduler and cursor store, with the worker's class, the work's unique
 * name, every preference the app has written, and what a notice says kept as they have always been.
 */
@Module
@InstallIn(SingletonComponent::class)
object SharedPollingModule {
    @Provides
    @Singleton
    fun feedCursorStore(
        @ApplicationContext context: Context,
    ): FeedCursorStore = DataStoreFeedCursorStore(context.notificationsDataStore, FEED_CURSOR_KEY_PREFIX)

    @Provides
    @Singleton
    fun pollUserStore(
        @ApplicationContext context: Context,
    ): PollUserStore = PollUserStore(context.notificationsDataStore)

    @Provides
    @Singleton
    fun cursorReset(
        store: Lazy<FeedCursorStore>,
        identity: ServerIdentity,
        pollUser: Lazy<PollUserStore>,
    ): CursorReset = SharedCursorReset(store.get(), identity::currentServerId, pollUser.get())

    @Provides
    @Singleton
    fun notificationPrefs(
        @ApplicationContext context: Context,
        reset: CursorReset,
    ): NotificationPrefs = NotificationPrefs(context.notificationsDataStore, reset)

    @Provides
    @Singleton
    fun cursorFeeds(
        store: FeedCursorStore,
        identity: ServerIdentity,
        pollUser: PollUserStore,
        logger: Logger,
    ): CursorFeeds = SharedCursorFeeds(store, identity::currentServerId, pollUser, logger)

    @Provides
    @Singleton
    fun workManagerPollScheduler(
        @ApplicationContext context: Context,
    ): WorkManagerPollScheduler = WorkManagerPollScheduler(context, NOTIFICATION_WORK_NAME, NotificationWorker::class.java)

    @Provides
    @Singleton
    fun notificationScheduler(scheduler: Lazy<WorkManagerPollScheduler>): NotificationScheduler =
        SharedNotificationScheduler(scheduler.get())

    @Provides
    @Singleton
    fun sharedPollReactor(
        notifier: SeerrNotifier,
        scheduler: WorkManagerPollScheduler,
        prefs: NotificationPrefs,
        connection: SeerrConnection,
    ): SharedPollReactor =
        SharedPollReactor(
            notifier = SeerrPollNotifier(notifier),
            scheduler = scheduler,
            pause = PrefsPollPauseStore(prefs),
            onStopPolling = {},
            anyPollable = { anyPollable(connection, prefs) },
        )

    @Provides
    fun notificationPoll(
        checker: NotificationsChecker,
        sharedReactor: Lazy<SharedPollReactor>,
        identity: ServerIdentity,
        prefs: NotificationPrefs,
    ): NotificationPoll = SharedNotificationPoll(checker, sharedReactor.get(), identity::currentServerId, prefs)

    @Provides
    fun notificationPlanning(
        connection: SeerrConnection,
        prefs: NotificationPrefs,
        identity: ServerIdentity,
        scheduler: WorkManagerPollScheduler,
        notifier: SeerrNotifier,
        @ApplicationScope scope: CoroutineScope,
        breadcrumbs: CrashBreadcrumbs,
    ): NotificationPlanning =
        SharedPlanning(connection, prefs, identity, scheduler, SeerrPollNotifier(notifier), scope, breadcrumbs.forPoll())
}
