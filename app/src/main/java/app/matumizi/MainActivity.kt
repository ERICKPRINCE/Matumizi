package app.matumizi

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matumizi.data.Prefs
import app.matumizi.notify.Notifier
import app.matumizi.ui.MatumiziApp
import app.matumizi.ui.MatumiziTheme
import app.matumizi.ui.ProvideMotion
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            vm.refreshPermissions()
        }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) vm.exportTo(uri)
        }

    // The person picks where the backup goes (Google Drive, Downloads, anywhere), so the app needs no
    // storage permission and the file never leaves the phone unless they choose a place that syncs.
    private val backupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) vm.backupTo(uri)
        }

    private val restoreLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.restoreFrom(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.ensureChannels(this)
        vm.refreshPermissions()

        if (savedInstanceState == null) {
            handleIntent(intent)
            // Ask once, the first time the app opens. After that the Home screen has a button for it.
            val prefs = Prefs(this)
            if (!prefs.askedPermissions && !vm.perms.value.ready) {
                prefs.askedPermissions = true
                askPermissions()
            }
        }

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            MatumiziTheme(dynamic = settings.dynamicColor) {
                // Tells everything below whether the phone has "Remove animations" on, so hand-timed motion can stand still.
                ProvideMotion {
                    MatumiziApp(
                        vm = vm,
                        onAskPermissions = { askPermissions() },
                        onOpenAppSettings = { openAppSettings() },
                        onOpenBatterySettings = { openBatterySettings() },
                        onExport = { exportLauncher.launch("matumizi-" + LocalDate.now() + ".csv") },
                        onBackup = { backupLauncher.launch("matumizi-backup-" + LocalDate.now() + ".json") },
                        // Any file type: providers label a .json file differently, and the app checks the contents itself.
                        onRestore = { restoreLauncher.launch(arrayOf("*/*")) }
                    )
                }
            }
        }
    }

    // Tapping the pop-up while the app is already open arrives here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    /** A tap on the notification carries the payment's id; open it so a reason can be typed. */
    private fun handleIntent(i: Intent?) {
        val id = i?.getLongExtra(Notifier.EXTRA_TX_ID, -1L) ?: -1L
        if (id > 0L) {
            vm.openEditor(id)
            i?.removeExtra(Notifier.EXTRA_TX_ID)
        }
    }

    private fun askPermissions() {
        val wanted = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(wanted.toTypedArray())
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        )
    }

    private fun openBatterySettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: Exception) {
            openAppSettings()
        }
    }
}
