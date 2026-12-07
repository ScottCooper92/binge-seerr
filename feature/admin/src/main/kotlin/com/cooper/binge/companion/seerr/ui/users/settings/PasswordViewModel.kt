package com.cooper.binge.companion.seerr.ui.users.settings

import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.seerr.SeerrUserPasswordBody
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * The password page. The server wants the current password only from a user changing their own
 * while they have one; a manager sets another's outright. A save leaves the fields blank: the
 * secret is never held past the write.
 */
@HiltViewModel(assistedFactory = PasswordViewModel.Factory::class)
class PasswordViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @Assisted private val userId: Int,
        private val analytics: Analytics = NoOpAnalytics,
    ) : CommitFormViewModel<PasswordSettings, Unit>(Unit, dispatcher, WriteReporting(analytics, connection, "user_password_save")) {
        init {
            reload()
        }

        override suspend fun load(): PasswordSettings =
            coroutineScope {
                val api = connection.api()
                val viewer = async { connection.authenticatedUser() }
                val info = api.userPasswordInfo(userId)
                val isSelf = viewer.await().id == userId
                PasswordSettings(hasPassword = info.hasPassword, currentRequired = isSelf && info.hasPassword)
            }

        override suspend fun write(draft: PasswordSettings): PasswordSettings {
            connection.api().updateUserPassword(
                userId,
                SeerrUserPasswordBody(
                    currentPassword = draft.current.takeIf { draft.currentRequired },
                    newPassword = draft.new,
                    confirmPassword = draft.confirm,
                ),
            )
            analytics.userSettingChanged("password")
            val isSelf = connection.authenticatedUser().id == userId
            return PasswordSettings(hasPassword = true, currentRequired = isSelf)
        }

        override fun canSave(draft: PasswordSettings): Boolean = draft.valid

        @AssistedFactory
        interface Factory {
            fun create(userId: Int): PasswordViewModel
        }
    }
