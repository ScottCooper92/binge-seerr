package com.cooper.binge.companion.seerr.seerr

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The server clears a user's quota only on an explicit `null` (#3132), and the client drops nulls (`explicitNulls = false`), so the
 * body is checked as the client's own configuration writes it.
 */
class SeerrUserMainSettingsEncodingTest {
    private val json = SeerrApiFactory(logRequests = false).json

    private fun body(dto: SeerrUserMainSettingsDto) = json.parseToJsonElement(json.encodeToString(dto)).jsonObject

    @Test
    fun `quota fields that are off go out as explicit nulls for both kinds`() {
        val sent = body(SeerrUserMainSettingsDto(username = "Alice"))

        for (key in listOf("movieQuotaLimit", "movieQuotaDays", "tvQuotaLimit", "tvQuotaDays")) {
            assertTrue("$key is in the body", key in sent)
            assertEquals(JsonNull, sent.getValue(key))
        }
    }

    @Test
    fun `an override that is on sends its numbers, and the other kind still sends nulls`() {
        val sent = body(SeerrUserMainSettingsDto(tvQuotaLimit = 98, tvQuotaDays = 7))

        assertEquals(JsonPrimitive(98), sent.getValue("tvQuotaLimit"))
        assertEquals(JsonPrimitive(7), sent.getValue("tvQuotaDays"))
        assertEquals(JsonNull, sent.getValue("movieQuotaLimit"))
        assertEquals(JsonNull, sent.getValue("movieQuotaDays"))
    }

    @Test
    fun `other absent fields are still left out`() {
        val sent = body(SeerrUserMainSettingsDto(username = "Alice"))

        assertFalse("email" in sent)
        assertFalse("globalTvQuotaLimit" in sent)
        assertEquals("Alice", sent.getValue("username").jsonPrimitive.contentOrNull)
    }

    @Test
    fun `a body reads back to the same record`() {
        val dto = SeerrUserMainSettingsDto(username = "Alice", movieQuotaLimit = 3, movieQuotaDays = 14, globalTvQuotaLimit = 5)

        assertEquals(dto, json.decodeFromString<SeerrUserMainSettingsDto>(json.encodeToString(dto)))
        assertEquals(SeerrUserMainSettingsDto(), json.decodeFromString<SeerrUserMainSettingsDto>("{}"))
    }
}
