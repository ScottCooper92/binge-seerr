package com.cooper.binge.companion.seerr.ui.users.settings

import com.cooper.homelab.core.presentation.editor.ReadBackCheck

/**
 * What the server keeps of the account's general settings, as it stores them: text is trimmed, the email is lowercased, a quota that is not overridden is the
 * server's own, and what the page derives from the record (the role, the email's rules, the defaults) is not something it sends.
 */
internal fun userGeneralReadBack(): ReadBackCheck<GeneralSettings> =
    ReadBackCheck.normalised { form ->
        form.copy(
            accountType = null,
            role = UserRole.User,
            displayName = form.displayName.trim(),
            fallbackName = "",
            email = form.email.trim().lowercase(),
            loadedEmail = "",
            emailRequired = false,
            discordId = form.discordId.trim(),
            locale = form.locale.trim(),
            region = form.region.trim(),
            streamingRegion = form.streamingRegion?.trim(),
            originalLanguage = form.originalLanguage.trim(),
            movieQuotaLimit = if (form.movieQuotaOverride) form.movieQuotaLimit else 0,
            movieQuotaDays = if (form.movieQuotaOverride) form.movieQuotaDays else 0,
            tvQuotaLimit = if (form.tvQuotaOverride) form.tvQuotaLimit else 0,
            tvQuotaDays = if (form.tvQuotaOverride) form.tvQuotaDays else 0,
            defaultMovieQuota = null,
            defaultTvQuota = null,
            canEditQuotas = false,
            canEditEmail = false,
        )
    }

/**
 * Permissions are kept as the bits the page sent, so the choice must come back as chosen. The bits the record was read at are the
 * server's to move on, so they are not compared.
 */
internal fun permissionReadBack(): ReadBackCheck<PermissionSettings> = ReadBackCheck.normalised { it.copy(original = 0) }

/**
 * The events each agent sends are what a save changes; the rest of the record (the agents' values, the lists the page offers) is read
 * with it and is not part of what was sent. A server that does not report the events at all is read back as the draft's own
 * ([withEventsOf]), so it is never taken for a save that was lost.
 */
internal fun eventsOnly(settings: NotificationSettings): NotificationSettings =
    NotificationSettings(agents = NotificationAgent.entries.associateWith { AgentSettings(types = settings.agent(it).types) })

internal fun NotificationSettings.withEventsOf(sent: NotificationSettings): NotificationSettings =
    copy(agents = agents + NotificationAgent.entries.associateWith { agent(it).copy(types = sent.agent(it).types) })
