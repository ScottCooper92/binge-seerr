package com.cooper.binge.companion.seerr.seerr

import com.cooper.binge.companion.seerr.demo.isDemo
import com.cooper.homelab.core.diagnostics.keepPath
import com.cooper.homelab.core.foundation.LogField
import com.cooper.homelab.core.foundation.Logger
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.foundation.warn
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.HttpException
import java.io.IOException
import kotlin.time.Duration.Companion.nanoseconds

private const val TAG = "SeerrRequest"
private const val PEEK_LIMIT_BYTES = 64L * 1024
private const val HTTP_FAILURE_MIN = 400

/**
 * Writes one warning to the Diagnostics log for each call to the saved server that failed, and nothing for a call that succeeded or
 * that the app cancelled itself. It is the outermost interceptor, so it sees the answer every other interceptor has settled: a
 * session [SeerrSessionInterceptor] marked as refused, the local network and cleartext refusals, an unusable credential. The failure
 * is named by [toServerFailure], the same rules a screen reads it by, and an entry holds only the method, the path (kept without
 * its host, query or ids by the log), the status, the failure's case and how long the call took. Never the server's words, an
 * exception's message or anything the request carried. The demo's address is not a server and is not logged.
 */
internal class SeerrRequestLogInterceptor(
    private val logger: Logger,
    private val repeats: RepeatedFailures = RepeatedFailures(),
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.isDemo()) return chain.proceed(request)
        val started = System.nanoTime()
        val response =
            try {
                chain.proceed(request)
            } catch (e: IOException) {
                if (!chain.call().isCanceled()) {
                    report(Failed(request.method, request.url.toString(), null, e.failureCase(), started))
                }
                throw e
            }
        if (response.code < HTTP_FAILURE_MIN) {
            repeats.recovered()
        } else {
            report(Failed(request.method, request.url.toString(), response.code, response.failureCase(), started))
        }
        return response
    }

    private fun report(failed: Failed) {
        when (val count = repeats.count(failed.key)) {
            1 -> failed.log(logger)
            else -> if (count.isPowerOfTen()) failed.logRepeated(logger, count)
        }
    }
}

/** One failed call, by what the entry keeps. [url] is kept as a path by the log, so it never reaches an entry whole. */
private class Failed(
    val method: String,
    val url: String,
    val status: Int?,
    val failure: ServerFailure,
    private val started: Long,
) {
    /** The same failure of the same call: ids are replaced in a path, so a poll of one id and of the next read as one. */
    val key: String = "$method ${keepPath(url)} $status ${failure::class.simpleName}"

    fun log(logger: Logger) {
        val elapsed = (System.nanoTime() - started).nanoseconds
        logger.warn(TAG, "a request failed", fields(LogField.Elapsed("took", elapsed)))
    }

    fun logRepeated(
        logger: Logger,
        count: Int,
    ) {
        logger.warn(TAG, "a request kept failing", fields(LogField.Count("times", count.toLong())))
    }

    private fun fields(extra: LogField): List<LogField> =
        listOfNotNull(
            LogField.Text("method", method),
            LogField.Path(url),
            status?.let { LogField.Status("status", it) },
            LogField.Case("failure", failure),
            extra,
        )
}

private const val TEN = 10

private fun Int.isPowerOfTen(): Boolean {
    var rest = this
    if (rest < TEN) return false
    while (rest % TEN == 0) rest /= TEN
    return rest == 1
}

/**
 * Adds the [SeerrRequestLogInterceptor] as the outermost interceptor, so it sees each call's final answer: what [SeerrSessionInterceptor]
 * marked, and the refusals the app makes itself. One [repeats] is shared by every client a factory builds, so a probe of a down
 * server does not repeat what the cached client already wrote. With no [logger] it adds nothing.
 */
internal fun OkHttpClient.Builder.logFailures(
    logger: Logger?,
    repeats: RepeatedFailures,
): OkHttpClient.Builder = if (logger == null) this else addInterceptor(SeerrRequestLogInterceptor(logger, repeats))

/**
 * How often each failed call has failed since the last answer that was not a failure, so a server that is down and polled every few
 * seconds writes the first failure and then a count at ten, a hundred and so on, and does not push every other entry out of a log
 * that keeps the last 500. A call that works again ends the run, so the next failure is written in full.
 */
internal class RepeatedFailures(
    private val capacity: Int = MAX_KEYS,
) {
    private val counts = LinkedHashMap<String, Int>()

    /** How many times [key] has failed in this run, counting this one. */
    @Synchronized
    fun count(key: String): Int {
        if (counts.size >= capacity && key !in counts) counts.remove(counts.keys.first())
        val next = (counts[key] ?: 0) + 1
        counts[key] = next
        return next
    }

    /** Ends every run: the next failure of any call is written in full. */
    @Synchronized
    fun recovered() {
        counts.clear()
    }

    private companion object {
        const val MAX_KEYS = 64
    }
}

private fun Response.failureCase(): ServerFailure =
    runBlocking { HttpException(retrofit2.Response.error<Any>(peekBody(PEEK_LIMIT_BYTES), this@failureCase)).toServerFailure() }

private fun IOException.failureCase(): ServerFailure = runBlocking { toServerFailure() }
