package de.example.wifidiagnose.data

import java.net.NetworkInterface

enum class MacType { RANDOMIZED, DEVICE, UNKNOWN }

data class MacInfo(
    /** Lesbare MAC-Adresse oder null, wenn Android sie der App nicht herausgibt. */
    val address: String? = null,
    val source: String? = null,
    val type: MacType = MacType.UNKNOWN,
    /** Android hat nur die Platzhalter-Adresse 02:00:00:00:00:00 geliefert. */
    val placeholderSeen: Boolean = false
)

/**
 * Liest die MAC-Adresse, soweit Android das normalen Apps erlaubt, und erkennt
 * anhand des "locally administered"-Bits (Bit 1 des ersten Bytes), ob es sich
 * um eine zufällige/lokal vergebene Adresse handelt.
 *
 * Wichtig: Es wird nichts verändert. Android erlaubt Apps ohne Systemrechte
 * weder das Ändern noch (ab Android 10/11) das Lesen der echten MAC.
 */
object MacInspector {

    const val PLACEHOLDER = "02:00:00:00:00:00"

    /** Normalisiert Eingaben wie "AA-BB-CC-DD-EE-FF" zu "aa:bb:cc:dd:ee:ff". */
    fun normalize(input: String): String? {
        val hex = input.filter { it.isLetterOrDigit() }.lowercase()
        if (hex.length != 12 || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        return hex.chunked(2).joinToString(":")
    }

    /** Zufällig (lokal vergeben) oder Hersteller-/Geräte-MAC? Null bei ungültiger Eingabe. */
    fun classify(mac: String): MacType? {
        val normalized = normalize(mac) ?: return null
        val firstByte = normalized.substring(0, 2).toInt(16)
        val locallyAdministered = (firstByte and 0x02) != 0
        return if (locallyAdministered) MacType.RANDOMIZED else MacType.DEVICE
    }

    fun inspect(reportedByWifiInfo: String?): MacInfo {
        var placeholderSeen = false
        val candidates = listOf(
            "WifiInfo" to reportedByWifiInfo,
            "NetworkInterface (wlan0)" to readInterfaceMac()
        )
        for ((source, raw) in candidates) {
            val mac = raw?.let { normalize(it) } ?: continue
            if (mac == PLACEHOLDER) {
                placeholderSeen = true
                continue
            }
            return MacInfo(mac, source, classify(mac) ?: MacType.UNKNOWN, placeholderSeen)
        }
        return MacInfo(null, null, MacType.UNKNOWN, placeholderSeen)
    }

    /** Ab Android 11 liefert das für normale Apps null; ab Android 10 oft ebenfalls. */
    private fun readInterfaceMac(): String? = try {
        NetworkInterface.getByName("wlan0")
            ?.hardwareAddress
            ?.joinToString(":") { "%02x".format(it.toInt() and 0xff) }
    } catch (e: Exception) {
        null
    }
}
