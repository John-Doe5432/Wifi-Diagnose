package de.example.wifidiagnose

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.wifidiagnose.ui.DashboardActions
import de.example.wifidiagnose.ui.DashboardScreen
import de.example.wifidiagnose.ui.WifiViewModel
import de.example.wifidiagnose.ui.theme.WifiDiagnoseTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WifiViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WifiDiagnoseTheme {
                WifiDiagnoseApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Falls der Nutzer die Berechtigung in den App-Einstellungen geändert hat.
        viewModel.refreshPermission()
    }
}

@Composable
private fun WifiDiagnoseApp(viewModel: WifiViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermission() }

    val actions = remember(viewModel, context) {
        DashboardActions(
            onRequestLocation = {
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            },
            // Öffnet die System-Einstellungen; dort kann der Nutzer selbst entscheiden.
            onOpenWifiSettings = {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            },
            onOpenAppSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            },
            onRecheck = viewModel::recheck,
            onManualMacChange = viewModel::onManualMacChanged
        )
    }

    DashboardScreen(state = state, actions = actions)
}
