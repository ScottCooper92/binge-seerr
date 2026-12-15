package com.cooper.binge.companion.seerr.seerr

import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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

private const val UNUSABLE_CREDENTIAL_HEADER = "X-Binge-Unusable-Credential"

/**
 * Answers every call with a marked 401 and opens no socket. The health interceptors outside it read that as a rejected credential,
 * which sends the user to sign-in, where a thrown [IOException] would read as an unreachable server; [UnusableCredentialThrower]
 * outside them turns it into the exception.
 */
internal class UnusableCredentialInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        Response
            .Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(HTTP_UNAUTHORIZED)
            .message("Unauthorized")
            .header(UNUSABLE_CREDENTIAL_HEADER, "1")
            .body("".toResponseBody())
            .build()
}

/** Throws [UnusableCredentialException] for the answer [UnusableCredentialInterceptor] gave, once the health has seen it. */
internal class UnusableCredentialThrower : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.header(UNUSABLE_CREDENTIAL_HEADER) == null) return response
        response.close()
        throw UnusableCredentialException()
    }
}
