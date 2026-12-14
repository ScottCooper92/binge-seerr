package com.cooper.binge.companion.seerr.di

import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.GenreNameSource
import com.cooper.binge.companion.seerr.discover.SeerrTitleListRepository
import com.cooper.binge.companion.seerr.discover.TitleListRepository
import com.cooper.binge.companion.seerr.discover.sliders.HubCardLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubFirstFrames
import com.cooper.binge.companion.seerr.discover.sliders.HubHeroLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.HubScoreSource
import com.cooper.binge.companion.seerr.discover.sliders.HubTileLoader
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtrasSource
import com.cooper.binge.companion.seerr.discover.sliders.SeerrHubFirstFrames
import com.cooper.binge.companion.seerr.discover.sliders.SeerrHubMediaSource
import com.cooper.binge.companion.seerr.discover.sliders.SeerrHubScoreSource
import com.cooper.binge.companion.seerr.discover.sliders.SeerrHubTitleExtras
import com.cooper.binge.companion.seerr.discover.title.OwnWatchlistRepository
import com.cooper.binge.companion.seerr.discover.title.SeerrOwnWatchlistRepository
import com.cooper.binge.companion.seerr.discover.title.SeerrWatchlistTitleFacts
import com.cooper.binge.companion.seerr.discover.title.SeriesDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.TitleDetailsRepository
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFactsSource
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.seerr.TitleCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

/** What the discovery hubs read titles through. */
@Module
@InstallIn(SingletonComponent::class)
object HubsModule {
    @Provides
    @Singleton
    fun titleListRepository(
        connection: SeerrConnection,
        statuses: TitleStatusStore,
        titles: TitleCache,
        @IoDispatcher io: CoroutineDispatcher,
    ): TitleListRepository =
        SeerrTitleListRepository(api = connection::api, profile = connection::profile, io = io, titles = titles, statuses = statuses)

    @Provides
    @Singleton
    fun genreNameSource(
        titles: TitleListRepository,
        language: ContentLanguage,
    ): GenreNameSource = GenreNameSource(titles) { language.tag }

    /** The language the signed-in user's titles are read in, and the one place a change to it is heard (#3225). */
    @Provides
    @Singleton
    fun contentLanguage(
        titles: TitleCache,
        @ApplicationScope scope: CoroutineScope,
    ): ContentLanguage = ContentLanguage(forgetTitles = titles::clear, scope = scope)

    @Provides
    @Singleton
    fun hubFirstFrames(connection: SeerrConnection): HubFirstFrames = SeerrHubFirstFrames(connection::cachedProfileOrNull)

    @Provides
    @Singleton
    fun hubMediaSource(
        connection: SeerrConnection,
        titles: TitleCache,
        statuses: TitleStatusStore,
        @IoDispatcher io: CoroutineDispatcher,
    ): HubMediaSource =
        SeerrHubMediaSource(
            api = connection::api,
            profile = connection::profile,
            titles = titles,
            io = io,
            serverUrl = { connection.current().baseUrl },
            statuses = statuses,
        )

    @Provides
    fun hubCardLoader(
        titles: TitleListRepository,
        media: HubMediaSource,
        genres: GenreNameSource,
    ): HubCardLoader = HubCardLoader(titles, media, genres)

    @Provides
    @Singleton
    fun hubScoreSource(
        connection: SeerrConnection,
        @IoDispatcher io: CoroutineDispatcher,
    ): HubScoreSource = SeerrHubScoreSource(api = connection::api, profile = connection::profile, io = io)

    @Provides
    fun hubHeroLoader(
        titles: TitleListRepository,
        media: HubMediaSource,
        scores: HubScoreSource,
        genres: GenreNameSource,
    ): HubHeroLoader = HubHeroLoader(titles, media, scores, genres)

    @Provides
    fun hubTitleExtras(
        movies: TitleDetailsRepository,
        series: SeriesDetailsRepository,
    ): HubTitleExtrasSource = SeerrHubTitleExtras(movies, series)

    @Provides
    fun watchlistTitleFacts(
        movies: TitleDetailsRepository,
        series: SeriesDetailsRepository,
    ): WatchlistTitleFactsSource = SeerrWatchlistTitleFacts(movies, series)

    @Provides
    fun ownWatchlist(
        connection: SeerrConnection,
        @IoDispatcher io: CoroutineDispatcher,
    ): OwnWatchlistRepository = SeerrOwnWatchlistRepository(api = connection::api, userId = { connection.authenticatedUser().id }, io = io)

    @Provides
    fun hubTileLoader(titles: TitleListRepository): HubTileLoader = HubTileLoader(titles)
}
