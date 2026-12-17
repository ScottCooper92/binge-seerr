package com.cooper.binge.companion.seerr.ui.discover.title

import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.util.requestDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seerr dates a media record when it creates it, so only a version in the library shows "Added to the library". */
class ServicesAddedAtTest {
    private fun rowsFor(status: SeerrMediaStatusCode?): List<ServiceRow> {
        val instance = MediaInstance(false, status, null, null, null, addedAt = ADDED_AT)
        val media =
            MediaRecord(1, isTv = true, instances = listOf(instance), canSetStatus = false, canClearData = false, canDeleteFiles = false)
        return servicesContent(listOf(requestDetail(media = media)), TitleKind.Series, tmdbId = 1) { false }.flatMap { it.rows }
    }

    @Test
    fun `a requested title with a date shows no added row, and no media server group`() {
        listOf(
            SeerrMediaStatusCode.Pending,
            SeerrMediaStatusCode.Processing,
            SeerrMediaStatusCode.Deleted,
            SeerrMediaStatusCode.Unknown,
            null,
        ).forEach { assertTrue("$it", rowsFor(it).isEmpty()) }
    }

    @Test
    fun `an available or partially available title shows its date`() {
        listOf(SeerrMediaStatusCode.Available, SeerrMediaStatusCode.PartiallyAvailable)
            .forEach { assertEquals("$it", listOf(ServiceRow.AddedAt(ADDED_AT)), rowsFor(it)) }
    }

    private companion object {
        const val ADDED_AT = "2026-05-01T08:00:00.000Z"
    }
}
