package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupActionsTest {
    private val modes = mutableListOf<SeerrSignInMode>()
    private val fields = mutableListOf<Pair<String, String>>()

    private val actions =
        SetupActions(
            onEditAddress = {},
            onInspect = {},
            onChangeServer = {},
            onSelectMode = { modes += it },
            onEditField = { id, value -> fields += id to value },
            onConnect = {},
            onPlexLaunched = {},
            onCancelLink = {},
            onRequestPasswordReset = {},
        )

    @Test
    fun `an edit that changes a field sends that field and nothing else`() {
        actions.editForm(SignInForm(mode = SeerrSignInMode.Local, email = "a@b.c", password = "pw")) { copy(email = "x@y.z") }

        assertEquals(listOf(FIELD_EMAIL to "x@y.z"), fields)
        assertEquals(emptyList<SeerrSignInMode>(), modes)
    }

    @Test
    fun `an edit that changes the mode sends the mode before its fields`() {
        actions.editForm(SignInForm(mode = SeerrSignInMode.ApiKey)) { copy(mode = SeerrSignInMode.Local, email = "a@b.c") }

        assertEquals(listOf(SeerrSignInMode.Local), modes)
        assertEquals(listOf(FIELD_EMAIL to "a@b.c"), fields)
    }

    @Test
    fun `an edit that changes nothing sends nothing`() {
        actions.editForm(SignInForm(mode = SeerrSignInMode.ApiKey, apiKey = "k")) { copy(apiKey = "k") }

        assertEquals(emptyList<SeerrSignInMode>(), modes)
        assertEquals(emptyList<Pair<String, String>>(), fields)
    }

    @Test
    fun `each field id sets its own field`() {
        val form = SIGN_IN_FIELD_IDS.fold(SignInForm()) { acc, id -> acc.withField(id, "v-$id") }

        val expected = SignInForm(SeerrSignInMode.ApiKey, "v-$FIELD_API_KEY", "v-$FIELD_USERNAME", "v-$FIELD_EMAIL", "v-$FIELD_PASSWORD")
        assertEquals(expected, form)
    }
}
