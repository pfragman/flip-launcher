package com.pfragman.fliplauncher.setup

import android.content.Context
import android.net.ConnectivityManager
import java.net.Inet4Address
import java.net.InetAddress

/** This phone's address in the network it is in, Wi-Fi or mobile. Only ever shown: the launcher has no internet permission. */
object OwnAddress {
    fun find(context: Context): String? {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = connectivity.getLinkProperties(connectivity.activeNetwork) ?: return null
        return choose(network.linkAddresses.map { it.address })
    }

    /** The short kind if there is one; null without a network. */
    fun choose(addresses: List<InetAddress>): String? {
        val usable = addresses.filterNot { it.isLoopbackAddress || it.isLinkLocalAddress || it.isTranslated() }
        val address = usable.firstOrNull { it is Inet4Address } ?: usable.firstOrNull()
        return address?.hostAddress?.substringBefore('%')
    }

    /** Every phone in an IPv6-only mobile network has the same 192.0.0.x inside. */
    private fun InetAddress.isTranslated(): Boolean = this is Inet4Address && hostAddress.orEmpty().startsWith("192.0.0.")
}
