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
            applicationUrl = form.applicationUrl.trim().trimEnd('/'),
            locale = form.locale.trim(),
            discoverRegion = form.discoverRegion.trim(),
            streamingRegion = form.streamingRegion?.trim(),
            originalLanguage = form.originalLanguage.trim(),
            youtubeUrl = form.youtubeUrl?.trim(),
            blocklist =
                form.blocklist?.copy(
                    region = form.blocklist.region?.trim(),
                    languages = form.blocklist.languages?.trim(),
                    tags = "",
                    tagsLimit = form.blocklist.tagsLimit.trim(),
                ),
        )
    }

/**
 * A notification agent's options are stored trimmed. One left blank is sent as null and not stored, and a switch that was never set reads
 * back as false, which is the same switch. A number is the number sent, whatever it was typed as. The rest of what the server answers with is the agent's own record, not the draft's.
 */
internal fun agentReadBackCheck(): ReadBackCheck<AgentForm> =
    ReadBackCheck.normalised { form ->
        form.copy(
            options =
                form.options
                    .mapValues { (option, value) ->
                        if (option.kind == OptionKind.Number) value.trim().toIntOrNull()?.toString() ?: value.trim() else value.trim()
                    }.filterValues { it.isNotEmpty() && it != "false" },
            raw = kotlinx.serialization.json.JsonObject(emptyMap()),
        )
    }

/**
 * What the page sends and what it reads back are the page's own two mappings, so the draft is compared as it would come back from
 * them: the timeout in whole milliseconds, a port or TTL as the number sent, a trimmed name.
 */
internal fun networkReadBackCheck(): ReadBackCheck<NetworkForm> = ReadBackCheck.normalised { it.toDto().toForm() }

/**
 * The slider list is the order and each slider's switch, and the server answers with the same sliders, so the draft is compared as it
 * would be read: a title that is blank is no title.
 */
internal fun slidersReadBackCheck(): ReadBackCheck<List<DiscoverSlider>> =
    ReadBackCheck.normalised { sliders -> sliders.map { it.copy(title = it.title?.takeIf { title -> title.isNotBlank() }) } }

/** A custom slider's title and data are stored trimmed, as [toBody] sends them. */
internal fun sliderReadBackCheck(): ReadBackCheck<SliderForm> =
    ReadBackCheck.normalised { it.copy(title = it.title.trim(), data = it.data.trim()) }

/**
 * An override rule is stored in the server's own encoding, so the draft is compared as it comes back from the page's own two
 * mappings: ids sorted, languages tidied, a blank folder no folder.
 */
internal fun overrideRuleReadBackCheck(): ReadBackCheck<OverrideRuleForm> = ReadBackCheck.normalised { it.toDto().toForm() }
