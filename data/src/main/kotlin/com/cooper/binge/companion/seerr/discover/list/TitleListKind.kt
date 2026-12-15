package com.cooper.binge.companion.seerr.discover.list

import kotlinx.serialization.Serializable

/** A list someone has already made, which "See all" opens as a plain list and not as a Discover grid. Serializable, as part of a saved route. */
@Serializable
enum class TitleListKind { Trending, Watchlist }
