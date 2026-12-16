package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.seerr.SeerrCastDto
import com.cooper.binge.companion.seerr.seerr.SeerrCreditsDto
import com.cooper.binge.companion.seerr.seerr.SeerrEpisodeDto
import com.cooper.binge.companion.seerr.seerr.SeerrMediaInfoDto
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrNamedDto
import com.cooper.binge.companion.seerr.seerr.SeerrPublicSettings
import com.cooper.binge.companion.seerr.seerr.SeerrRequestSeasonDto
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestSummaryDto
import com.cooper.binge.companion.seerr.seerr.SeerrRequestUserDto
import com.cooper.binge.companion.seerr.seerr.SeerrSeasonStatusDto
import com.cooper.binge.companion.seerr.seerr.SeerrTvDetailsDto
import com.cooper.binge.companion.seerr.seerr.SeerrTvSeasonDto
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesMappingTest {
    private val seasons =
        listOf(
            SeerrTvSeasonDto(id = 10, seasonNumber = 0, name = "Specials", episodeCount = 3, airDate = "2010-01-01"),
            SeerrTvSeasonDto(id = 11, seasonNumber = 1, name = "Season 1", episodeCount = 10, airDate = "2011-04-17"),
            SeerrTvSeasonDto(id = 12, seasonNumber = 2, name = "Season 2", episodeCount = 10, airDate = "2012-04-01"),
            SeerrTvSeasonDto(id = 13, seasonNumber = 3, name = "Season 3", episodeCount = 0),
            SeerrTvSeasonDto(id = 14, seasonNumber = 4, name = "Season 4", episodeCount = 10),
        )

    private fun show(media: SeerrMediaInfoDto? = null) =
        SeerrTvDetailsDto(
            id = 1399,
            name = "A Show",
            firstAirDate = "2011-04-17",
            episodeRunTime = listOf(0, 55),
            seasons = seasons,
            mediaInfo = media,
            nextEpisodeToAir = SeerrEpisodeDto(name = "The Next One", airDate = "2026-12-01", episodeNumber = 3, seasonNumber = 4),
        )

    private fun map(
        dto: SeerrTvDetailsDto,
        settings: SeerrPublicSettings = SeerrPublicSettings(),
        mayRequest4k: Boolean = false,
        mayViewAllRequests: Boolean = true,
    ) = dto.toSeriesDetails(
        region = "US",
        mayRequest = true,
        mayRequest4k = mayRequest4k,
        viewerId = 7,
        mayViewAllRequests = mayViewAllRequests,
        settings = settings,
        webUrl = "https://seerr.example/tv/1399",
    )

    @Test
    fun `seasons with no episode and the specials are left out unless the server lists specials`() {
        assertEquals(listOf(1, 2, 4), map(show()).seasons.map { it.number })
        assertEquals(listOf(0, 1, 2, 4), map(show(), SeerrPublicSettings(enableSpecialEpisodes = true)).seasons.map { it.number })
    }

    @Test
    fun `a season carries its poster as a URL and its overview unless blank`() {
        val dto =
            show().copy(
                seasons =
                    listOf(
                        SeerrTvSeasonDto(seasonNumber = 1, episodeCount = 8, posterPath = "/s1.jpg", overview = "The first."),
                        SeerrTvSeasonDto(seasonNumber = 2, episodeCount = 8, posterPath = null, overview = "  "),
                        SeerrTvSeasonDto(seasonNumber = 3, episodeCount = 8),
                    ),
            )

        val seasons = map(dto).seasons

        assertEquals("/s1.jpg".toTmdbPosterUrl(), seasons[0].posterUrl)
        assertEquals("The first.", seasons[0].overview)
        assertNull(seasons[1].posterUrl)
        assertNull(seasons[1].overview)
        assertNull(seasons[2].posterUrl)
        assertNull(seasons[2].overview)
    }

    @Test
    fun `a partly available show reports each season and offers the rest`() {
        val media =
            SeerrMediaInfoDto(
                status = SeerrMediaStatusCode.PartiallyAvailable,
                seasons =
                    listOf(
                        SeerrSeasonStatusDto(1, SeerrMediaStatusCode.Available),
                        SeerrSeasonStatusDto(2, SeerrMediaStatusCode.Processing),
                    ),
            )

        val series = map(show(media))

        assertEquals(
            listOf(TitleAvailability.Available, TitleAvailability.Processing, TitleAvailability.None),
            series.seasons.map { it.standard },
        )
        assertTrue(series.standard.mayRequest)
        assertEquals(
            listOf(4),
            series.seasonChoices.standard
                .filter { it.isOpen }
                .map { it.number },
        )
    }

    @Test
    fun `a show whose every season is covered offers no request`() {
        val media =
            SeerrMediaInfoDto(
                seasons = listOf(1, 2, 4).map { SeerrSeasonStatusDto(it, SeerrMediaStatusCode.Available) },
            )

        assertFalse(map(show(media)).standard.mayRequest)
    }

    @Test
    fun `an open request covers its seasons but a declined or completed one does not`() {
        val open = SeerrRequestSummaryDto(1, SeerrRequestStatusCode.Pending, seasons = listOf(SeerrRequestSeasonDto(2)))
        val declined = SeerrRequestSummaryDto(2, SeerrRequestStatusCode.Declined, seasons = listOf(SeerrRequestSeasonDto(4)))
        val completed = SeerrRequestSummaryDto(3, SeerrRequestStatusCode.Completed, seasons = listOf(SeerrRequestSeasonDto(1)))

        val series = map(show(SeerrMediaInfoDto(requests = listOf(open, declined, completed))))

        assertEquals(listOf(TitleAvailability.None, TitleAvailability.Pending, TitleAvailability.None), series.seasons.map { it.standard })
    }

    @Test
    fun `4K is judged apart from standard`() {
        val media =
            SeerrMediaInfoDto(
                seasons = listOf(SeerrSeasonStatusDto(1, SeerrMediaStatusCode.Available, status4k = SeerrMediaStatusCode.Unknown)),
                requests =
                    listOf(
                        SeerrRequestSummaryDto(5, SeerrRequestStatusCode.Approved, is4k = true, seasons = listOf(SeerrRequestSeasonDto(2))),
                    ),
            )

        val series = map(show(media), mayRequest4k = true)

        assertEquals(listOf(TitleAvailability.None, TitleAvailability.Pending, TitleAvailability.None), series.seasons.map { it.fourK })
        assertEquals(
            listOf(TitleAvailability.Available, TitleAvailability.None, TitleAvailability.None),
            series.seasons.map { it.standard },
        )
    }

    @Test
    fun `without 4K there is no 4K version and no 4K season state`() {
        val series = map(show())

        assertNull(series.fourK)
        assertTrue(series.seasons.all { it.fourK == null })
    }

    @Test
    fun `the facts the server gave come through and an empty runtime is skipped`() {
        val series = map(show())

        assertEquals(55, series.episodeRuntimeMinutes)
        assertEquals("2011", series.firstAirYear)
        assertEquals("The Next One", series.nextEpisode?.name)
        assertTrue(series.partialRequests)
    }

    @Test
    fun `a show's genres keep the id each one's discover filter takes, beside the names`() {
        val series = map(show().copy(genres = listOf(SeerrNamedDto(18, "Drama"), SeerrNamedDto(10765, "Sci-Fi & Fantasy"))))

        assertEquals(listOf("Drama", "Sci-Fi & Fantasy"), series.genres)
        assertEquals(listOf(TitleGenre(18, "Drama"), TitleGenre(10765, "Sci-Fi & Fantasy")), series.genreTags)
    }

    @Test
    fun `a show keeps its networks and its production companies apart, each with its logo where it has one`() {
        val dto =
            show().copy(
                networks = listOf(SeerrNamedDto(49, "HBO", "/hbo.png")),
                productionCompanies = listOf(SeerrNamedDto(3268, "HBO Entertainment", null)),
            )

        val series = map(dto)

        assertEquals(listOf(49), series.networks.map { it.id })
        val network = series.networks.single()
        assertEquals(true, network.logoUrl?.endsWith("/hbo.png"))
        assertEquals(listOf(3268), series.studios.map { it.id })
        val studio = series.studios.single()
        assertEquals(null, studio.logoUrl)
    }

    @Test
    fun `the partial requests setting is carried`() {
        assertFalse(map(show(), SeerrPublicSettings(partialRequestsEnabled = false)).partialRequests)
    }

    @Test
    fun `a person listed twice in the cast reads once`() {
        val dto =
            show().copy(
                credits = SeerrCreditsDto(cast = listOf(SeerrCastDto(1, "A", "One", null, 0), SeerrCastDto(1, "A", "Two", null, 1))),
            )

        assertEquals(listOf("One, Two"), map(dto).cast.map { it.role })
    }

    @Test
    fun `another user's request is dropped for a viewer who may not view requests and kept for one who may`() {
        val mine = SeerrRequestSummaryDto(1, SeerrRequestStatusCode.Pending, requestedBy = SeerrRequestUserDto(id = 7))
        val theirs = SeerrRequestSummaryDto(2, SeerrRequestStatusCode.Pending, requestedBy = SeerrRequestUserDto(id = 8))
        val dto = show(SeerrMediaInfoDto(id = 1, status = SeerrMediaStatusCode.Pending, requests = listOf(mine, theirs)))

        assertEquals(listOf(1), map(dto, mayViewAllRequests = false).requests.map { it.id })
        assertEquals(listOf(1, 2), map(dto, mayViewAllRequests = true).requests.map { it.id })
    }
}
