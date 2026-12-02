package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestSummaryDto
import com.cooper.binge.companion.seerr.seerr.SeerrRequestUserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleRequestMappingTest {
    @Test
    fun `a request keeps who made it and when, as the title's answer says them`() {
        val request =
            SeerrRequestSummaryDto(
                id = 4,
                status = SeerrRequestStatusCode.Pending,
                createdAt = "2024-05-01T10:00:00.000Z",
                requestedBy = SeerrRequestUserDto(id = 3, displayName = "Alex"),
            ).toTitleRequest()

        assertEquals(3, request.requesterId)
        assertEquals("Alex", request.requestedBy)
        assertEquals(1_714_557_600_000L, request.requestedAtMillis)
    }

    @Test
    fun `a request the answer does not attribute has neither`() {
        val request = SeerrRequestSummaryDto(id = 4).toTitleRequest()

        assertNull(request.requestedBy)
        assertNull(request.requestedAtMillis)
    }
}
