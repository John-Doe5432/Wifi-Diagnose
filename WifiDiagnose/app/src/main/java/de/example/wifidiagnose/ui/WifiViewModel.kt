package de.example.wifidiagnose.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Network
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.example.wifidiagnose.data.InternetState
import de.example.wifidiagnose.data.MacInfo
import de.example.wifidiagnose.data.MacInspector
import de.example.wifidiagnose.data.MacType
import de.example.wifidiagnose.data.ProbeOutcome
import de.example.wifidiagnose.data.ProbeUi
import de.example.wifidiagnose.data.SIGNAL_HISTORY_SIZE
import de.example.wifidiagnose.data.ScanUi
import de.example.wifidiagnose.data.WifiMonitor
import de.example.wifidiagnose.data.WifiSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class UiState(
    val wifi: WifiSnapshot = WifiSnapshot(),
    val internet: InternetState = InternetState.NOT_CONNECTED,
    val probe: ProbeUi = ProbeUi.Idle,
    val mac: MacInfo = MacInfo(),
    val locationGranted: Boolean = false,
    val manualMacInput: String = "",
    val manualMacNormalized: String? = null,
    val manualMacType: MacType? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class WifiViewModel(app: Application) : AndroidViewModel(app) {

    private val monitor = WifiMonitor(app)

    private val locationGranted = MutableStateFlow(hasLocationPermission())
    private val probe = MutableStateFlow<ProbeUi>(ProbeUi.Idle)
    private val manualMac = MutableStateFlow("")
    private var probeJob: Job? = null

    private val scanUi = MutableStateFlow<ScanUi>(ScanUi.Idle)
    val scanState: StateFlow<ScanUi> = scanUi
    private var scanJob: Job? = null

    /** Signalstärke im Sekundentakt für das Diagramm (läuft nur, solange die App sichtbar ist). */
    val rssiHistory: StateFlow<List<Int?>> = flow {
        while (true) {
            emit(monitor.currentRssi())
            delay(1_000)
        }
    }
        .scan(emptyList<Int?>()) { acc, value -> (acc + listOf(value)).takeLast(SIGNAL_HISTORY_SIZE) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Bei geänderter Berechtigung neu registrieren, damit die SSID sichtbar wird.
    private val snapshot: StateFlow<WifiSnapshot> = locationGranted
        .flatMapLatest { monitor.observe() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WifiSnapshot())

    val uiState: StateFlow<UiState> = combine(
        snapshot, probe, manualMac, locationGranted
    ) { wifi, probeState, manual, location ->
        UiState(
            wifi = wifi,
            internet = deriveInternetState(wifi, probeState),
            probe = probeState,
            mac = MacInspector.inspect(wifi.reportedMac),
            locationGranted = location,
            manualMacInput = manual,
            manualMacNormalized = MacInspector.normalize(manual),
            manualMacType = MacInspector.classify(manual)
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        // Ist das WLAN verbunden, aber nicht von Android validiert, testen wir aktiv nach.
        viewModelScope.launch {
            snapshot
                .map { Triple(it.network, it.validated, it.captivePortal) }
                .distinctUntilChanged()
                .collectLatest { (net, validated, _) ->
                    when {
                        net == null || validated -> {
                            probeJob?.cancel()
                            probe.value = ProbeUi.Idle
                        }
                        else -> {
                            delay(1_500) // Android braucht einen Moment für die eigene Prüfung
                            startProbe(net)
                        }
                    }
                }
        }
    }

    fun startScan() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            scanUi.value = ScanUi.Running
            scanUi.value = monitor.scan()
        }
    }

    fun recheck() {
        startProbe(snapshot.value.network)
    }

    fun onManualMacChanged(value: String) {
        manualMac.value = value.take(32)
    }

    fun refreshPermission() {
        locationGranted.value = hasLocationPermission()
    }

    private fun startProbe(network: Network?) {
        probeJob?.cancel()
        if (network == null) {
            probe.value = ProbeUi.Idle
            return
        }
        probeJob = viewModelScope.launch {
            probe.value = ProbeUi.Running
            probe.value = ProbeUi.Done(monitor.probe(network))
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
}

/** Fasst Android-Validierung und aktiven Test zu einer verständlichen Diagnose zusammen. */
internal fun deriveInternetState(wifi: WifiSnapshot, probe: ProbeUi): InternetState = when {
    !wifi.connected -> InternetState.NOT_CONNECTED
    wifi.captivePortal -> InternetState.CAPTIVE_PORTAL
    wifi.validated -> InternetState.ONLINE
    probe is ProbeUi.Done -> when (probe.result.outcome) {
        ProbeOutcome.OK -> InternetState.ONLINE
        ProbeOutcome.CAPTIVE_PORTAL -> InternetState.CAPTIVE_PORTAL
        ProbeOutcome.DNS_FAILED -> InternetState.DNS_PROBLEM
        ProbeOutcome.UNREACHABLE -> InternetState.NO_INTERNET
    }
    else -> InternetState.CHECKING
}
