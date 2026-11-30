package com.cooper.binge.companion.seerr.ui.tv

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.handoff.lanIpv4
import com.cooper.binge.companion.seerr.handoff.localNetwork

/** Octets of an IPv4 address the network prefix keeps: a home network's first three, as in 192.168.86. */
private const val PREFIX_OCTETS = 3

/**
 * This TV's own home network, as the first three octets of its LAN IPv4 address ("192.168.86"), or null with no such
 * address. Read once from the link the TV is on; it makes no network call. A server is usually on the same network, so the
 * address step shows it to help spot a typo and offers it as the empty field's start.
 */
@Composable
internal fun rememberTvLanPrefix(): String? {
    val context = LocalContext.current
    return remember(context) { attempt { context.lanPrefix() }.getOrNull() }
}

private fun Context.lanPrefix(): String? {
    val connectivity = getSystemService(ConnectivityManager::class.java) ?: return null
    val network = localNetwork() ?: return null
    val address =
        connectivity
            .getLinkProperties(network)
            ?.linkAddresses
            ?.map { it.address }
            ?.lanIpv4() ?: return null
    return address.hostAddress
        ?.split('.')
        ?.takeIf { it.size == PREFIX_OCTETS + 1 }
        ?.take(PREFIX_OCTETS)
        ?.joinToString(".")
}
