package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PERSON_ID = 9001
private const val PERSON_WITH_ONLY_A_BIOGRAPHY = 9002
private const val PERSON_WITH_ONLY_A_PHOTO = 9003
private const val PERSON_WITH_NEITHER = 9101

/** The person page's reads answer from the demo's model: a person the title pages list, and credits that are demo titles. */
class DemoPersonTest {
    private val apis = SeerrApiFactory(logRequests = false)

    private fun demo(block: suspend (SeerrApi) -> Unit) = runTest { apis.anonymous(DEMO_ORIGIN, block) }

    @Test
    fun `a person the title pages list has a page and credits that are demo titles, one of them listed twice`() =
        demo { api ->
            val person = api.personDetails(PERSON_ID)
            val credits = api.personCredits(PERSON_ID)
            val castIds = credits.cast.map { it.id }

            assertEquals("Alex Sample", person.name)
            assertTrue(castIds.isNotEmpty())
            assertTrue(castIds.size > castIds.distinct().size)
            assertTrue(credits.cast.all { credit -> DEMO_TITLES.any { it.tmdbId == credit.id } })
            assertTrue(credits.crew.all { it.job == "Director" })
        }

    @Test
    fun `the demo has a person with a photo and a biography, one with only either, and one with neither`() =
        demo { api ->
            val full = api.personDetails(PERSON_ID)
            val noBiography = api.personDetails(PERSON_WITH_ONLY_A_PHOTO)
            val noPhoto = api.personDetails(PERSON_WITH_ONLY_A_BIOGRAPHY)
            val neither = api.personDetails(PERSON_WITH_NEITHER)

            assertTrue(full.profilePath != null && !full.biography.isNullOrBlank())
            assertTrue(noBiography.profilePath != null && noBiography.biography == null)
            assertTrue(noPhoto.profilePath == null && !noPhoto.biography.isNullOrBlank())
            assertTrue(neither.profilePath == null && neither.biography == null)
        }
}
