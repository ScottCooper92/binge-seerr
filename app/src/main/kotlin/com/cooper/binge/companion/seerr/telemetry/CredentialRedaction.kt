package com.cooper.binge.companion.seerr.telemetry

import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.homelab.core.diagnostics.RedactionLiterals
import com.cooper.homelab.core.diagnostics.Redactor
import com.cooper.homelab.core.diagnostics.follow
import com.cooper.homelab.core.diagnostics.redactionLiteralsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion

/**
 * Keeps [Redactor] told about what the saved connection holds, through the shared library's `follow`: its address and its API key
 * or session cookie, replaced wherever they appear, and its host (with its port, and bare), replaced only as a whole token so a
 * short host name cannot blank the app's own text. The shared library's `redactionLiteralsFor` works out which is which.
 * A literal that is gone stops being replaced.
 * [onSettled] is called once the redactor has taken the first saved connection (or none), and again at the end if reading it fails or
 * stops, so the log held back until then ([HeldLogger]) is never held for good.
 */
internal fun Redactor.followCredentials(
    credentials: Flow<SeerrCredentials?>,
    scope: CoroutineScope,
    onSettled: () -> Unit = {},
): Job =
    follow(
        flow {
            credentials.map { it?.literals() }.collect {
                emit(it)
                // emit returns once the redactor has taken the literals, so the first call to onSettled is after it knows them.
                onSettled()
            }
        }.onCompletion { onSettled() },
        scope,
    )

private fun SeerrCredentials.literals(): RedactionLiterals {
    val secret =
        when (val credential = auth) {
            is SeerrAuth.ApiKey -> credential.key
            is SeerrAuth.Session -> credential.cookie
        }
    return redactionLiteralsFor(baseUrl = baseUrl, secrets = listOf(secret))
}
