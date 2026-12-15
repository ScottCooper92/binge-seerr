package com.cooper.binge.companion.seerr.ui.settings.server

import com.cooper.homelab.core.presentation.editor.ReadBackCheck

/** The server keeps limits of at least zero and days above zero, and falls back to its own where a value is out of range. */
internal fun serverUsersReadBackCheck(): ReadBackCheck<ServerUsersSettings> =
    ReadBackCheck.normalised {
        it.copy(
            movieLimit = it.movieLimit.coerceAtLeast(0),
            movieDays = it.movieDays.takeIf { days -> days > 0 } ?: DEFAULT_LIMIT_DAYS,
            tvLimit = it.tvLimit.coerceAtLeast(0),
            tvDays = it.tvDays.takeIf { days -> days > 0 } ?: DEFAULT_LIMIT_DAYS,
        )
    }

/**
 * Text is stored as the server tidies it: trimmed. What the page derives from the record, and the blocklist's tags, which a page of
 * their own edits, are not compared.
 */
internal fun serverGeneralReadBackCheck(): ReadBackCheck<ServerGeneralSettings> =
    ReadBackCheck.normalised { form ->
        form.copy(
            applicationTitle = form.applicationTitle.trim(),
            applicationUrl = form.applicationUrl.trim(),
            locale = form.locale.trim(),
            discoverRegion = form.discoverRegion.trim(),
            streamingRegion = form.streamingRegion?.trim(),
            originalLanguage = form.originalLanguage.trim(),
            youtubeUrl = form.youtubeUrl?.trim(),
            blocklist = form.blocklist?.copy(tags = "", tagsLimit = form.blocklist.tagsLimit.trim()),
        )
    }

/**
 * A notification agent's options are stored trimmed. One left blank is sent as null and not stored, and a switch that was never set reads
 * back as false, which is the same switch. The rest of what the server answers with is the agent's own record, not the draft's.
 */
internal fun agentReadBackCheck(): ReadBackCheck<AgentForm> =
    ReadBackCheck.normalised { form ->
        form.copy(
            options =
                form.options
                    .mapValues {
                        it.value.trim()
                    }.filterValues { it.isNotEmpty() && it != "false" },
            raw = kotlinx.serialization.json.JsonObject(emptyMap()),
        )
    }

/** The timeout is stored in milliseconds and read back in seconds, so it is compared as a number; a port is a number whatever it was typed as. */
internal fun networkReadBackCheck(): ReadBackCheck<NetworkForm> =
    ReadBackCheck.normalised { form ->
        form.copy(
            apiRequestTimeout = form.apiRequestTimeout?.let { it.toTimeoutSeconds()?.stripTrailingZeros()?.toPlainString() ?: it.trim() },
            proxy =
                form.proxy?.copy(
                    host = form.proxy.host.trim(),
                    port = form.proxy.port.trim(),
                    bypassFilter = form.proxy.bypassFilter.trim(),
                ),
            dnsCache = form.dnsCache?.copy(minTtl = form.dnsCache.minTtl.trim(), maxTtl = form.dnsCache.maxTtl.trim()),
        )
    }
