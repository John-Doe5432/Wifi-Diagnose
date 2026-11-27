package de.example.wifidiagnose.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.wifidiagnose.data.InternetState
import de.example.wifidiagnose.data.MacInspector
import de.example.wifidiagnose.data.MacType
import de.example.wifidiagnose.data.ProbeOutcome
import de.example.wifidiagnose.data.ProbeUi
import de.example.wifidiagnose.data.SIGNAL_HISTORY_SIZE
import de.example.wifidiagnose.data.ScanEntry
import de.example.wifidiagnose.data.ScanUi
import de.example.wifidiagnose.data.SignalQuality
import kotlin.math.roundToInt
import de.example.wifidiagnose.ui.theme.WifiTheme

class DashboardActions(
    val onRequestLocation: () -> Unit,
    val onOpenWifiSettings: () -> Unit,
    val onOpenAppSettings: () -> Unit,
    val onRecheck: () -> Unit,
    val onScan: () -> Unit,
    val onManualMacChange: (String) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: UiState,
    history: List<Int?>,
    scan: ScanUi,
    actions: DashboardActions
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "> WLAN_DIAGNOSE",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { StatusHero(state) }
            if (!state.locationGranted) {
                item { PermissionCard(actions) }
            }
            item { WifiCard(state) }
            item { SignalCard(state, history) }
            item { DiagnoseCard(state, actions) }
            item { ScannerCard(state, scan, actions) }
            item { MacCard(state, actions) }
            item { ManualMacCard(state, actions) }
            item { PrivacyCard() }
        }
    }
}

private class Hero(val title: String, val text: String, val color: Color, val icon: ImageVector)

@Composable
private fun heroFor(state: UiState): Hero {
    val c = WifiTheme.status
    return when (state.internet) {
        InternetState.NOT_CONNECTED -> Hero(
            "Nicht mit einem WLAN verbunden",
            "Verbinde dich mit einem WLAN-Netz, um die Diagnose zu starten.",
            c.warn, Icons.Default.Warning
        )
        InternetState.CHECKING -> Hero(
            "Verbindung wird geprüft …",
            "Das WLAN steht, die Internet-Erreichbarkeit wird gerade getestet.",
            c.info, Icons.Default.Refresh
        )
        InternetState.ONLINE -> Hero(
            "Verbunden – Internet verfügbar",
            "WLAN und Internetzugang funktionieren.",
            c.ok, Icons.Default.Check
        )
        InternetState.CAPTIVE_PORTAL -> Hero(
            "Anmeldung im WLAN nötig",
            "Das Netz leitet auf eine Anmeldeseite um (z. B. Hotel oder Café). " +
                "Öffne den Browser und melde dich dort an.",
            c.warn, Icons.Default.Warning
        )
        InternetState.DNS_PROBLEM -> Hero(
            "WLAN verbunden, Namensauflösung schlägt fehl",
            "Internetadressen können nicht aufgelöst werden (DNS). " +
                "Router neu starten oder einen anderen DNS-Server testen.",
            c.error, Icons.Default.Warning
        )
        InternetState.NO_INTERNET -> Hero(
            "WLAN verbunden, aber kein Internet",
            "Das Handy ist mit dem WLAN verbunden, erreicht das Internet aber nicht. " +
                "Prüfe Router und Modem oder eine Störung beim Anbieter.",
            c.error, Icons.Default.Warning
        )
    }
}

@Composable
private fun StatusHero(state: UiState) {
    val hero = heroFor(state)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = hero.color.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, hero.color.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(hero.color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(hero.icon, null, tint = hero.color, modifier = Modifier.size(28.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(hero.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    hero.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(actions: DashboardActions) {
    SectionCard("Berechtigung für den WLAN-Namen") {
        Text(
            "Android gibt den Namen (SSID) des WLANs nur frei, wenn der Standortzugriff erlaubt ist. " +
                "Die App liest keinen Standort und sendet nichts ins Netz.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = actions.onRequestLocation, shape = ButtonShape) { Text("Erlauben") }
            OutlinedButton(onClick = actions.onOpenAppSettings, shape = ButtonShape) { Text("App-Einstellungen") }
        }
    }
}

@Composable
private fun WifiCard(state: UiState) {
    val wifi = state.wifi
    val status = WifiTheme.status
    SectionCard("WLAN-Informationen") {
        if (!wifi.connected) {
            Text(
                "Keine WLAN-Verbindung aktiv.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionCard
        }
        val ssidText = wifi.ssid ?: if (state.locationGranted) {
            "Nicht verfügbar (Standortdienste aktiv?)"
        } else {
            "Berechtigung fehlt"
        }
        InfoRow("Netzwerk (SSID)", ssidText)

        val quality = wifi.signalQuality
        val qualityColor = when (quality) {
            SignalQuality.EXCELLENT, SignalQuality.GOOD -> status.ok
            SignalQuality.FAIR -> status.warn
            SignalQuality.WEAK -> status.error
            SignalQuality.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Verbindungsqualität",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignalBars(wifi.signalPercent, qualityColor)
                Text(
                    buildString {
                        append(quality.label)
                        wifi.rssi?.let { append(" ($it dBm)") }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = qualityColor
                )
            }
        }

        InfoRow("IP-Adresse", wifi.ipv4 ?: "–", mono = true)
        InfoRow("Gateway (Router)", wifi.gateway ?: "–", mono = true)
        InfoRow(
            "DNS-Server",
            if (wifi.dnsServers.isEmpty()) "–" else wifi.dnsServers.joinToString("\n"),
            mono = true
        )
        wifi.band?.let { InfoRow("Frequenzband", "$it (${wifi.frequencyMhz} MHz)") }
        wifi.standard?.let { InfoRow("WLAN-Standard", it) }
        wifi.linkSpeedMbps?.let { InfoRow("Verbindungsgeschwindigkeit", "$it Mbit/s") }
    }
}

@Composable
private fun DiagnoseCard(state: UiState, actions: DashboardActions) {
    val wifi = state.wifi
    val probe = state.probe
    SectionCard("Verbindungsdiagnose") {
        CheckRow(wifi.connected, "Mit WLAN verbunden")
        CheckRow(
            if (wifi.connected) wifi.ipv4 != null else false,
            "IP-Adresse vom Router erhalten",
            wifi.ipv4
        )
        CheckRow(
            when {
                !wifi.connected -> false
                wifi.validated -> true
                wifi.captivePortal -> false
                else -> null
            },
            "Von Android als „online“ bestätigt",
            if (wifi.captivePortal) "Anmeldeseite erkannt" else null
        )
        val probeOk: Boolean?
        val probeDetail: String
        when (probe) {
            is ProbeUi.Done -> {
                probeOk = probe.result.outcome == ProbeOutcome.OK
                probeDetail = probe.result.detail
            }
            ProbeUi.Running -> {
                probeOk = null
                probeDetail = "Test läuft …"
            }
            ProbeUi.Idle -> {
                probeOk = null
                probeDetail = "Noch nicht ausgeführt"
            }
        }
        CheckRow(probeOk, "Internet-Test über das WLAN (HTTP)", probeDetail)

        OutlinedButton(
            onClick = actions.onRecheck, shape = ButtonShape,
            enabled = wifi.connected && probe !is ProbeUi.Running
        ) {
            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
            Text("  Erneut prüfen")
        }
    }
}

@Composable
private fun MacCard(state: UiState, actions: DashboardActions) {
    val status = WifiTheme.status
    val mac = state.mac
    SectionCard("MAC-Adresse dieses Geräts im WLAN") {
        InfoRow("Adresse", mac.address ?: "Für Apps nicht lesbar", mono = mac.address != null)
        val (label, color) = when (mac.type) {
            MacType.RANDOMIZED -> "Zufällige MAC (privat)" to status.ok
            MacType.DEVICE -> "Geräte-MAC (hardwarebasiert)" to status.warn
            MacType.UNKNOWN -> "Typ nicht ermittelbar" to MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "MAC-Typ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Pill(label, color)
        }
        Text(
            text = if (mac.address == null) {
                (if (mac.placeholderSeen) "Android liefert hier nur den Platzhalter ${MacInspector.PLACEHOLDER}. " else "") +
                    "Seit Android 10 geben normale Apps die echte WLAN-MAC nicht mehr heraus, ab Android 11 " +
                    "auch nicht über NetworkInterface. Das ist ein Datenschutz-Schutz und lässt sich ohne " +
                    "Systemrechte nicht umgehen. Die tatsächliche Adresse findest du in den Systemeinstellungen " +
                    "bei den Details des verbundenen WLANs (je nach Hersteller unter „Datenschutz“ bzw. „MAC-Adresstyp“). " +
                    "Du kannst sie unten einfügen, um den Typ zu prüfen."
            } else {
                "Quelle: ${mac.source}. Der Typ wird am „locally administered“-Bit der Adresse erkannt " +
                    "(Heuristik – in seltenen Fällen kann ein Hersteller auch eine lokal vergebene Adresse nutzen)."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = actions.onOpenWifiSettings, shape = ButtonShape) { Text("WLAN-Einstellungen öffnen") }
    }
}

@Composable
private fun ManualMacCard(state: UiState, actions: DashboardActions) {
    val status = WifiTheme.status
    SectionCard("MAC-Adresstyp prüfen") {
        Text(
            "Füge eine MAC-Adresse aus den Android-Einstellungen ein. Die Prüfung läuft komplett lokal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.manualMacInput,
            onValueChange = actions.onManualMacChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("z. B. 5a:3c:91:0b:7e:42") },
            singleLine = true,
            shape = RoundedCornerShape(4.dp)
        )
        if (state.manualMacInput.isNotBlank()) {
            val normalized = state.manualMacNormalized
            when {
                normalized == null -> Pill("Ungültiges Format", status.error)
                normalized == MacInspector.PLACEHOLDER ->
                    Pill("Platzhalter von Android – keine echte MAC", status.warn)
                state.manualMacType == MacType.RANDOMIZED ->
                    Pill("Zufällige (lokal vergebene) MAC", status.ok)
                else -> Pill("Geräte-MAC (global eindeutig)", status.warn)
            }
        }
    }
}

@Composable
private fun PrivacyCard() {
    SectionCard("Datenschutz: MAC-Optionen unter Android") {
        PrivacyPoint(
            "Zufällige MAC (Standard)",
            "Seit Android 10 nutzt Android für jedes WLAN standardmäßig eine eigene, dauerhaft gleichbleibende " +
                "Zufalls-MAC. Das erschwert das Verfolgen über verschiedene Netze hinweg."
        )
        PrivacyPoint(
            "Geräte-MAC (pro Netzwerk wählbar)",
            "In den Details eines gespeicherten WLANs lässt sich auf die echte Geräte-MAC umstellen – nötig z. B. " +
                "bei MAC-Filtern im Router. Die Bezeichnung variiert je nach Hersteller."
        )
        PrivacyPoint(
            "Beim Suchen nach Netzen",
            "Auch beim Scannen (Probe Requests) verwendet Android seit Version 8 zufällige Adressen."
        )
        PrivacyPoint(
            "Häufigeres Wechseln (erweitert)",
            "Ab Android 11 gibt es versteckte bzw. für Entwickler gedachte Optionen für nicht-dauerhafte " +
                "Randomisierung; sie sind je nach Gerät und Version unterschiedlich verfügbar."
        )
        PrivacyPoint(
            "Nicht möglich",
            "Eine frei gewählte MAC setzen oder die Geräte-MAC ändern. Android erlaubt das Apps ohne Root " +
                "nicht – diese App versucht es deshalb auch nicht."
        )
        PrivacyPoint(
            "Zugriff für Apps",
            "Normale Apps erhalten die echte WLAN-MAC nicht (Platzhalter 02:00:00:00:00:00 bzw. null). " +
                "Diese App sendet keine Daten an Server; der einzige Netzzugriff ist der Verbindungstest " +
                "an connectivitycheck.gstatic.com (ohne personenbezogene Daten)."
        )
    }
}

@Composable
private fun PrivacyPoint(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Default.Info, null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp)
        )
    }
}

@Composable
private fun SignalCard(state: UiState, history: List<Int?>) {
    val status = WifiTheme.status
    val values = history.filterNotNull()
    SectionCard("Signalverlauf (letzte $SIGNAL_HISTORY_SIZE Sekunden)") {
        if (!state.wifi.connected) {
            Text(
                "Keine WLAN-Verbindung aktiv.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionCard
        }
        val color = when (state.wifi.signalQuality) {
            SignalQuality.EXCELLENT, SignalQuality.GOOD -> status.ok
            SignalQuality.FAIR -> status.warn
            SignalQuality.WEAK -> status.error
            SignalQuality.UNKNOWN -> MaterialTheme.colorScheme.primary
        }
        SignalChart(history, color)
        if (values.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SignalStat("Aktuell", "${values.last()} dBm")
                SignalStat("Durchschnitt", "${values.average().roundToInt()} dBm")
                SignalStat("Schwächster", "${values.min()} dBm")
                SignalStat("Stärkster", "${values.max()} dBm")
            }
        }
        Text(
            "Oben = starkes Signal (-30 dBm), unten = schwaches Signal (-100 dBm). " +
                "Tipp: Geh mit dem Handy durch die Wohnung und achte auf Einbrüche – so findest du Funklöcher.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SignalStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ScannerCard(state: UiState, scan: ScanUi, actions: DashboardActions) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionCard("WLAN-Scanner") {
        Text(
            "Zeigt WLAN-Netze in der Umgebung mit Signal, Kanal und Verschlüsselung. " +
                "Gleiche Kanäle bei mehreren Netzen können das WLAN verlangsamen. " +
                "Die Suche läuft nur auf deinem Handy, es wird nichts gesendet.",
            style = MaterialTheme.typography.bodySmall,
            color = muted
        )
        Button(
            onClick = actions.onScan, shape = ButtonShape,
            enabled = state.locationGranted && scan !is ScanUi.Running
        ) {
            Text(if (scan is ScanUi.Running) "Suche läuft …" else "Netze suchen")
        }
        if (!state.locationGranted) {
            Text(
                "Android erlaubt die Netzsuche nur mit Standort-Berechtigung (siehe oben).",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
        when (scan) {
            ScanUi.Idle -> Unit
            ScanUi.Running -> Unit
            ScanUi.NoPermission -> Text(
                "Die Standort-Berechtigung fehlt.",
                style = MaterialTheme.typography.bodyMedium,
                color = WifiTheme.status.error
            )
            ScanUi.LocationOff -> Text(
                "Bitte schalte die Standortdienste des Handys ein (Schnelleinstellungen → Standort). " +
                    "Android liefert WLAN-Suchergebnisse sonst nicht an Apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = WifiTheme.status.warn
            )
            is ScanUi.Done -> {
                if (scan.throttled) {
                    Text(
                        "Android begrenzt die Häufigkeit von Suchläufen. Angezeigt werden die zuletzt gefundenen Netze.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WifiTheme.status.warn
                    )
                }
                if (scan.networks.isEmpty()) {
                    Text("Keine Netze gefunden.", style = MaterialTheme.typography.bodyMedium, color = muted)
                } else {
                    Text(
                        "${scan.networks.size} Netze gefunden",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    scan.networks.forEach { net ->
                        NetworkRow(net, scan.networks, state.wifi.ssid)
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkRow(net: ScanEntry, all: List<ScanEntry>, currentSsid: String?) {
    val status = WifiTheme.status
    val color = when {
        net.rssi >= -67 -> status.ok
        net.rssi >= -75 -> status.warn
        else -> status.error
    }
    val percent = ((net.rssi + 100) * 2).coerceIn(0, 100)
    val sameChannel = all.count { it.band == net.band && it.channel == net.channel }
    val crowd = if (sameChannel > 1) " · $sameChannel Netze auf dem Kanal" else ""

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SignalBars(percent, color)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    net.ssid,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (currentSsid != null && net.ssid == currentSsid) {
                    Spacer(Modifier.width(8.dp))
                    Pill("Verbunden", status.info)
                }
            }
            Text(
                "${net.band} · Kanal ${net.channel} · ${net.security}$crowd",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "${net.rssi} dBm",
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}
