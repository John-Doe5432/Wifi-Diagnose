package de.example.wifidiagnose.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.URL
import java.net.UnknownHostException

/**
 * Beobachtet das WLAN über die offiziellen ConnectivityManager-APIs
 * (NetworkCallback). Es werden nur Daten gelesen – nichts wird verändert.
 */
class WifiMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val cm: ConnectivityManager =
        appContext.getSystemService(ConnectivityManager::class.java)
    private val wifiManager: WifiManager? =
        appContext.getSystemService(WifiManager::class.java)

    fun observe(): Flow<WifiSnapshot> = callbackFlow {
        var network: Network? = null
        var caps: NetworkCapabilities? = null
        var link: LinkProperties? = null

        fun publish() {
            trySend(buildSnapshot(network, caps, link))
        }

        val events = object : Events {
            override fun onCaps(n: Network, c: NetworkCapabilities) {
                network = n
                caps = c
                publish()
            }

            override fun onLink(n: Network, l: LinkProperties) {
                network = n
                link = l
                publish()
            }

            override fun onLost(n: Network) {
                if (network == n) {
                    network = null
                    caps = null
                    link = null
                    publish()
                }
            }
        }

        trySend(WifiSnapshot())

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback: ConnectivityManager.NetworkCallback =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) CallbackS(events)
            else CallbackLegacy(events)

        cm.registerNetworkCallback(request, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }

    private fun buildSnapshot(
        network: Network?,
        caps: NetworkCapabilities?,
        link: LinkProperties?
    ): WifiSnapshot {
        if (network == null || caps == null) return WifiSnapshot()

        // Ab Android 12 steckt die WifiInfo in den Capabilities (mit Standort-Flag),
        // davor holen wir sie über den WifiManager.
        val info: WifiInfo? = (caps.transportInfo as? WifiInfo) ?: legacyInfo()

        val ssid = info?.ssid
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotBlank() && it != UNKNOWN_SSID }

        val rssi = info?.rssi?.takeIf { it in -126..0 }
            ?: caps.signalStrength.takeIf { it in -126..0 }

        val ipv4 = link?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address }
            ?.hostAddress

        val gateway = link?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress

        @Suppress("DEPRECATION")
        val reportedMac = info?.macAddress

        return WifiSnapshot(
            connected = true,
            network = network,
            ssid = ssid,
            rssi = rssi,
            linkSpeedMbps = info?.linkSpeed?.takeIf { it > 0 },
            frequencyMhz = info?.frequency?.takeIf { it > 0 },
            standard = standardName(info),
            ipv4 = ipv4,
            gateway = gateway,
            dnsServers = link?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList(),
            validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            captivePortal = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
            reportedMac = reportedMac
        )
    }

    @Suppress("DEPRECATION")
    private fun legacyInfo(): WifiInfo? = try {
        wifiManager?.connectionInfo
    } catch (e: SecurityException) {
        null
    }

    private fun standardName(info: WifiInfo?): String? {
        if (info == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return when (info.wifiStandard) {
            1 -> "Legacy (802.11a/b/g)"
            4 -> "Wi-Fi 4 (802.11n)"
            5 -> "Wi-Fi 5 (802.11ac)"
            6 -> "Wi-Fi 6 (802.11ax)"
            7 -> "802.11ad"
            8 -> "Wi-Fi 7 (802.11be)"
            else -> null
        }
    }

    /**
     * Aktiver Test: ruft den Android-Verbindungstest (HTTP 204) explizit über
     * das WLAN auf – auch dann, wenn parallel mobile Daten aktiv sind.
     */
    suspend fun probe(network: Network): ProbeResult = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        try {
            val conn = network.openConnection(URL(PROBE_URL)) as HttpURLConnection
            try {
                conn.connectTimeout = 4_000
                conn.readTimeout = 4_000
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                val code = conn.responseCode
                val ms = SystemClock.elapsedRealtime() - start
                if (code == 204) {
                    ProbeResult(ProbeOutcome.OK, ms, "Antwort 204 nach $ms ms")
                } else {
                    ProbeResult(
                        ProbeOutcome.CAPTIVE_PORTAL, ms,
                        "Unerwartete Antwort (HTTP $code) – vermutlich Anmeldeseite"
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: UnknownHostException) {
            ProbeResult(ProbeOutcome.DNS_FAILED, null, "Namensauflösung (DNS) fehlgeschlagen")
        } catch (e: IOException) {
            ProbeResult(
                ProbeOutcome.UNREACHABLE, null,
                "Keine Verbindung zum Internet (${e.javaClass.simpleName})"
            )
        }
    }

    // --- Callback-Adapter ---------------------------------------------------

    private interface Events {
        fun onCaps(n: Network, c: NetworkCapabilities)
        fun onLink(n: Network, l: LinkProperties)
        fun onLost(n: Network)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private class CallbackS(private val e: Events) :
        ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO) {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
            e.onCaps(network, networkCapabilities)

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
            e.onLink(network, linkProperties)

        override fun onLost(network: Network) = e.onLost(network)
    }

    private class CallbackLegacy(private val e: Events) : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
            e.onCaps(network, networkCapabilities)

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
            e.onLink(network, linkProperties)

        override fun onLost(network: Network) = e.onLost(network)
    }

    private companion object {
        const val UNKNOWN_SSID = "<unknown ssid>"
        const val PROBE_URL = "http://connectivitycheck.gstatic.com/generate_204"
    }
}
