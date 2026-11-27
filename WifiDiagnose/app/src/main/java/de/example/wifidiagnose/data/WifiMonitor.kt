package de.example.wifidiagnose.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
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

    /** Aktuelle Signalstärke für den Verlauf (dBm) oder null, wenn nicht verbunden. */
    @Suppress("DEPRECATION")
    fun currentRssi(): Int? = try {
        wifiManager?.connectionInfo?.rssi?.takeIf { it in -126..0 }
    } catch (e: SecurityException) {
        null
    }

    /**
     * Sucht WLAN-Netze in der Umgebung. Android erlaubt das nur mit Standort-Berechtigung und
     * eingeschalteten Standortdiensten und begrenzt die Häufigkeit (ca. 4 Suchläufe / 2 Minuten).
     */
    @Suppress("DEPRECATION")
    suspend fun scan(): ScanUi {
        val wm = wifiManager ?: return ScanUi.Done(emptyList(), false)
        val granted = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return ScanUi.NoPermission

        val location = appContext.getSystemService(LocationManager::class.java)
        if (location != null && !location.isLocationEnabled) return ScanUi.LocationOff

        val started = try {
            wm.startScan()
        } catch (e: SecurityException) {
            false
        }
        if (started) delay(3_000) // kurz auf frische Ergebnisse warten

        val raw = try {
            wm.scanResults
        } catch (e: SecurityException) {
            return ScanUi.NoPermission
        }

        val entries = raw
            .map { r ->
                ScanEntry(
                    ssid = r.SSID.orEmpty().ifBlank { "(verstecktes Netz)" },
                    band = bandOf(r.frequency),
                    channel = channelOf(r.frequency),
                    rssi = r.level,
                    security = securityOf(r.capabilities.orEmpty())
                )
            }
            .groupBy { it.ssid to it.band }
            .map { (_, group) -> group.maxByOrNull { it.rssi }!! }
            .sortedByDescending { it.rssi }
            .take(40)

        return ScanUi.Done(entries, throttled = !started)
    }

    private fun bandOf(f: Int): String = when {
        f in 2400..2500 -> "2,4 GHz"
        f in 4900..5900 -> "5 GHz"
        f in 5925..7125 -> "6 GHz"
        else -> "?"
    }

    private fun channelOf(f: Int): Int = when {
        f == 2484 -> 14
        f in 2400..2500 -> (f - 2407) / 5
        f in 4900..5900 -> (f - 5000) / 5
        f in 5925..7125 -> (f - 5950) / 5
        else -> 0
    }

    private fun securityOf(cap: String): String = when {
        "SAE" in cap || "WPA3" in cap -> if ("PSK" in cap) "WPA2/WPA3" else "WPA3"
        "OWE" in cap -> "Verschlüsselt (OWE)"
        "WPA2" in cap || "RSN" in cap -> "WPA2"
        "WPA" in cap -> "WPA"
        "WEP" in cap -> "WEP (unsicher)"
        else -> "Offen"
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
