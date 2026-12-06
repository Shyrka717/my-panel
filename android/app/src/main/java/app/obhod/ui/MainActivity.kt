package app.obhod.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.obhod.security.Integrity
import app.obhod.ui.screens.AppScaffold
import app.obhod.vpn.ObhodVpnService

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val notifPermission = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { /* result ignored; tunnel works regardless */ }

        val vpnPermission = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == RESULT_OK) startTunnel()
        }

        setContent {
            ObhodTheme {
                val running by vm.running.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val status by vm.status.collectAsStateWithLifecycle()
                val proxyAlive by vm.proxyAlive.collectAsStateWithLifecycle()
                val proxyExit by vm.proxyExit.collectAsStateWithLifecycle()
                val stats by vm.stats.collectAsStateWithLifecycle()
                AppScaffold(
                    running = running,
                    settings = settings,
                    deviceId = vm.deviceId,
                    status = status,
                    proxyAlive = proxyAlive,
                    proxyExit = proxyExit,
                    stats = stats,
                    onToggle = {
                        if (running) stopTunnel()
                        else requestAndConnect(notifPermission, vpnPermission)
                    },
                    onStrategy = vm::setStrategy,
                    onCustomArgs = vm::setCustomArgs,
                    onLicense = vm::setLicense,
                    onIpv6 = vm::setIpv6,
                    onStartOnBoot = vm::setStartOnBoot,
                )
            }
        }
    }

    private fun requestAndConnect(
        notif: androidx.activity.result.ActivityResultLauncher<String>,
        vpn: androidx.activity.result.ActivityResultLauncher<Intent>,
    ) {
        if (vm.licenseState() != Integrity.State.OK) {
            android.widget.Toast.makeText(
                this,
                when (vm.licenseState()) {
                    Integrity.State.BAD_SIGNATURE -> "Целостность сборки нарушена"
                    Integrity.State.NO_LICENSE -> "Введите лицензионный ключ в настройках"
                    else -> "Неверный лицензионный ключ"
                },
                android.widget.Toast.LENGTH_LONG,
            ).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) vpn.launch(prepare) else startTunnel()
    }

    private fun startTunnel() {
        ContextCompat.startForegroundService(this, Intent(this, ObhodVpnService::class.java))
        vm.onServiceToggled(true)
    }

    private fun stopTunnel() {
        startService(Intent(this, ObhodVpnService::class.java).setAction(ObhodVpnService.ACTION_STOP))
        vm.onServiceToggled(false)
    }
}
