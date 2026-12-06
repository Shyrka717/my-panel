package app.obhod.core

import kotlinx.coroutines.flow.MutableStateFlow

/** Lightweight diagnostics shared between the VpnService and the UI. */
object Diag {
    /** Human-readable stage/last-error line. */
    val status = MutableStateFlow("Отключено")

    /** Whether a TCP connect to the local ByeDPI proxy (127.0.0.1:1080) succeeded. */
    val proxyAlive = MutableStateFlow(false)

    /** byedpi process exit code once it has died (null while running / not started). */
    val proxyExit = MutableStateFlow<Int?>(null)

    fun reset() {
        status.value = "Отключено"
        proxyAlive.value = false
        proxyExit.value = null
    }
}
