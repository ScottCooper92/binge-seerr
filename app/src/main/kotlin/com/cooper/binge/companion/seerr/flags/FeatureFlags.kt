package com.cooper.binge.companion.seerr.flags

import com.cooper.homelab.core.flags.FlagKey
import com.cooper.homelab.core.flags.SharedFlags

/**
 * Whether a settings search result for an on/off setting carries its own switch. It is a debug-only switch, so it has no remote
 * value and is deliberately not in [RemoteFlagKeys]: a Remote Config template must never be able to turn it on. Only a debug
 * build's developer override does, and a shipped build never shows the switches.
 */
val SearchToggles = FlagKey("search_toggles_enabled")

/** The flags Remote Config is asked for: the shared ones. */
val RemoteFlagKeys: List<FlagKey> = SharedFlags.all

/** Every flag the developer flags screen lists and can override. */
val AllFlagKeys: List<FlagKey> = RemoteFlagKeys + SearchToggles
