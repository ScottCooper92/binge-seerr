package com.cooper.binge.companion.seerr.discover.title

import com.cooper.binge.companion.seerr.seerr.SeerrNamedDto
import com.cooper.binge.companion.seerr.seerr.toTmdbLogoUrl

/** A production company or network, with its logo as a full URL where the server has one. */
internal fun SeerrNamedDto.toTitleCompany() = TitleCompany(id, name, logoPath?.takeIf(String::isNotBlank)?.toTmdbLogoUrl())
