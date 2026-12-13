package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.seerr.SeerrMovieDetailsDto
import com.cooper.binge.companion.seerr.seerr.SeerrNamedDto
import org.junit.Assert.assertEquals
import org.junit.Test

class MovieMappingTest {
    @Test
    fun `a film's genres keep the id each one's discover filter takes, beside the names`() {
        val dto = SeerrMovieDetailsDto(id = 603, genres = listOf(SeerrNamedDto(28, "Action"), SeerrNamedDto(878, "Science Fiction")))

        val movie = dto.toMovieDetails(null, mayRequest = true, mayRequest4k = false, viewerId = 7, mayViewAllRequests = true, webUrl = "")

        assertEquals(listOf("Action", "Science Fiction"), movie.genres)
        assertEquals(listOf(TitleGenre(28, "Action"), TitleGenre(878, "Science Fiction")), movie.genreTags)
    }

    @Test
    fun `a studio carries its logo as a full URL and one with no logo carries none`() {
        val dto =
            SeerrMovieDetailsDto(
                id = 603,
                productionCompanies =
                    listOf(
                        SeerrNamedDto(174, "Warner Bros.", "/ky0xOc5OrhzkZ1N6KyUxacfQsCk.png"),
                        SeerrNamedDto(79, "No Logo", null),
                    ),
            )

        val movie = dto.toMovieDetails(null, mayRequest = true, mayRequest4k = false, viewerId = 7, mayViewAllRequests = true, webUrl = "")
        val studios = movie.studios

        assertEquals(listOf(174, 79), studios.map { it.id })
        assertEquals(true, studios[0].logoUrl?.endsWith("/ky0xOc5OrhzkZ1N6KyUxacfQsCk.png"))
        assertEquals(null, studios[1].logoUrl)
    }
}
