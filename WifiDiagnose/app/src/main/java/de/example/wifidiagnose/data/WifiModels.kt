package de.example.wifidiagnose.data

import android.net.Network

/** Gesamtbewertung der Verbindung, wie sie in der Oberfläche angezeigt wird. */
enum class InternetState {
    NOT_CONNECTED,
    CHECKING,
    ONLINE,
    CAPTIVE_PORTAL,
    DNS_PROBLEM,
    NO_INTERNET
}

enum class SignalQuality(val label: String) {
    EXCELLENT("Sehr gut"),
    GOOD("Gut"),
    FAIR("Mittel"),
    WEAK("Schwach"),
    UNKNOWN("Unbekannt")
}

/** Momentaufnahme des aktuell verbundenen WLANs. */
data class WifiSnapshot(
    val connected: Boolean = false,
    val network: Network? = null,
    val ssid: String? = null,
    val rssi: Int? = null,
    val linkSpeedMbps: Int? = null,
    val frequencyMhz: Int? = null,
    val standard: String? = null,
    val ipv4: String? = null,
    val gateway: String? = null,
    val dnsServers: List<String> = emptyList(),
    /** Android hat per Verbindungstest bestätigt, dass Internet erreichbar ist. */
    val validated: Boolean = false,
    /** Android hat eine Anmeldeseite (Captive Portal) erkannt. */
    val captivePortal: Boolean = false,
    /** Wert von WifiInfo.getMacAddress() – auf modernem Android nur ein Platzhalter. */
    val reportedMac: String? = null
) {
    val signalQuality: SignalQuality
        get() {
            val r = rssi ?: return SignalQuality.UNKNOWN
            return when {
                r >= -55 -> SignalQuality.EXCELLENT
                r >= -67 -> SignalQuality.GOOD
                r >= -75 -> SignalQuality.FAIR
                else -> SignalQuality.WEAK
            }
        }

    /** Grobe Prozentangabe (-100 dBm = 0 %, -50 dBm = 100 %). */
    val signalPercent: Int?
        get() = rssi?.let { ((it + 100) * 2).coerceIn(0, 100) }

    val band: String?
        get() {
            val f = frequencyMhz ?: return null
            return when {
                f in 2400..2500 -> "2,4 GHz"
                f in 4900..5900 -> "5 GHz"
                f in 5925..7125 -> "6 GHz"
                else -> null
            }
        }
}

/** Ergebnis des aktiven HTTP-Tests über das WLAN. */
enum class ProbeOutcome { OK, CAPTIVE_PORTAL, DNS_FAILED, UNREACHABLE }

data class ProbeResult(
    val outcome: ProbeOutcome,
    val latencyMs: Long?,
    val detail: String
)

sealed interface ProbeUi {
    data object Idle : ProbeUi
    data object Running : ProbeUi
    data class Done(val result: ProbeResult) : ProbeUi
}

/** Anzahl der Messpunkte (eine Messung pro Sekunde) im Signalverlauf. */
const val SIGNAL_HISTORY_SIZE = 60

/** Ein in der Umgebung gefundenes WLAN-Netz (pro Name und Band das stärkste). */
data class ScanEntry(
    val ssid: String,
    val band: String,
    val channel: Int,
    val rssi: Int,
    val security: String
)

sealed interface ScanUi {
    data object Idle : ScanUi
    data object Running : ScanUi
    data object NoPermission : ScanUi
    data object LocationOff : ScanUi
    /** throttled = Android hat den neuen Suchlauf begrenzt, die Liste ist der letzte Stand. */
    data class Done(val networks: List<ScanEntry>, val throttled: Boolean) : ScanUi
}
