package app.obhod.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.obhod.data.AppSettings
import app.obhod.data.SettingsRepository
import app.obhod.security.Integrity
import app.obhod.vpn.ObhodVpnService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SettingsRepository(app)

    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _running = MutableStateFlow(ObhodVpnService.isRunning())
    val running: StateFlow<Boolean> = _running.asStateFlow()

    val deviceId: String = Integrity.deviceId(app)

    init {
        viewModelScope.launch {
            while (true) {
                _running.value = ObhodVpnService.isRunning()
                delay(1000)
            }
        }
    }

    fun licenseState(): Integrity.State =
        Integrity.check(getApplication(), settings.value.licenseKey)

    fun onServiceToggled(running: Boolean) { _running.value = running }

    fun setStrategy(id: String) = viewModelScope.launch { repo.setStrategy(id) }
    fun setCustomArgs(v: String) = viewModelScope.launch { repo.setCustomArgs(v) }
    fun setLicense(v: String) = viewModelScope.launch { repo.setLicense(v) }
    fun setIpv6(v: Boolean) = viewModelScope.launch { repo.setIpv6(v) }
    fun setStartOnBoot(v: Boolean) = viewModelScope.launch { repo.setStartOnBoot(v) }
}
