package com.cooper.binge.companion.seerr.seerr

import java.io.IOException

/**
 * A credential that cannot be sent as an HTTP header value, such as a key with a non-ASCII or control character. It is read as a
 * rejected credential, like the server's own refusal. The message is fixed and there is no cause: OkHttp's own refusal of
 * such a value quotes the whole of it.
 */
class UnusableCredentialException : IOException("The credential cannot be sent in a request header")

private const val HEADER_TAB = '\t'
private const val HEADER_FIRST_PRINTABLE = '\u0020'
private const val HEADER_LAST_PRINTABLE = '\u007e'

/** Whether every character may be in an HTTP header value, by the rule OkHttp enforces: a tab or printable ASCII. */
internal fun String.isHeaderSafe(): Boolean = all { it == HEADER_TAB || it in HEADER_FIRST_PRINTABLE..HEADER_LAST_PRINTABLE }
