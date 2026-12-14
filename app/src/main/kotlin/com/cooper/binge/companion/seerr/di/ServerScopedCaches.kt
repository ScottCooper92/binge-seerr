package com.cooper.binge.companion.seerr.di

import com.cooper.binge.companion.seerr.data.IssueStore
import com.cooper.binge.companion.seerr.data.MediaStatusStore
import com.cooper.binge.companion.seerr.data.RequestStore
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.UserStore
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.homelab.core.presentation.search.RecentSearches
import javax.inject.Inject
import javax.inject.Provider

/**
 * The stores of what one server returned, cleared together when the connected server changes, and with them the settings search's
 * recents, which name pages of one account. The genre names come through a [Provider], because the source reads through the connection
 * that holds this class.
 */
class ServerScopedCaches
    @Inject
    constructor(
        private val issues: IssueStore,
        private val requests: RequestStore,
        private val users: UserStore,
        private val statuses: MediaStatusStore,
        private val titleStatuses: TitleStatusStore,
        private val genreNames: Provider<GenreNameSource>,
        private val recentSearches: RecentSearches,
        private val contentLanguage: ContentLanguage,
    ) {
        suspend fun clearAll() {
            issues.clearAll()
            requests.clearAll()
            users.clearAll()
            statuses.clearAll()
            titleStatuses.clear()
            genreNames.get().clear()
            recentSearches.clear()
            contentLanguage.forget()
        }
    }
