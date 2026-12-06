package app.obhod.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import app.obhod.R
import app.obhod.core.ByeDpi
import app.obhod.core.Logger
import app.obhod.core.TProxyService
import app.obhod.data.SettingsRepository
import app.obhod.ui.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Local VpnService. The tun interface is routed into an in-process tun2socks
 * (hev-socks5-tunnel) that forwards to a local ByeDPI SOCKS5 proxy. No traffic
 * ever leaves the device through any external server — the "VPN" is only the
 * OS-sanctioned way to intercept packets without root.
 */
class ObhodVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private lateinit var byeDpi: ByeDpi

    override fun onCreate() {
        super.onCreate()
        byeDpi = ByeDpi(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stop(); return START_NOT_STICKY }
            else -> start()
        }
        return START_STICKY
    }

    private fun start() {
        if (TProxyService.TProxyIsRunning()) return
        val settings = runBlocking { SettingsRepository(applicationContext).settings.first() }
        startForegroundCompat()
        try {
            Logger.log(TAG, "=== старт туннеля === стратегия=${settings.strategyId} args=${settings.effectiveArgs().joinToString(" ")} ipv6=${settings.ipv6}")
            Logger.log(TAG, "QUIC (UDP/443) блокируется в туннеле → YouTube принудительно на TCP (DNS UDP/53 проходит)")
            app.obhod.core.Diag.status.value = "Запуск byedpi…"
            byeDpi.start(PROXY_HOST, PROXY_PORT, settings.effectiveArgs())
            probeProxy()

            val builder = Builder()
                .setSession("Обход")
                .setMtu(MTU)
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("1.1.1.1")
                .addDnsServer("8.8.8.8")
            if (settings.ipv6) {
                builder.addAddress("fd00:1:1:1::2", 64).addRoute("::", 0)
            }
            builder.setConfigureIntent(activityIntent())
            // Never tunnel our own traffic (the local proxy), or we loop.
            val excluded = runCatching { builder.addDisallowedApplication(packageName); true }.getOrDefault(false)
            Logger.log(TAG, "tun: mtu=$MTU addr=10.0.0.2/32 route=0.0.0.0/0 dns=1.1.1.1,8.8.8.8 ipv6=${settings.ipv6} self-excluded=$excluded")
            if (!excluded) Logger.log(TAG, "ВНИМАНИЕ: не удалось исключить своё приложение — возможна петля трафика")

            val fd = builder.establish() ?: error("establish() вернул null")
            tun = fd
            Logger.log(TAG, "VpnService.establish() ок, fd=${fd.fd}")

            app.obhod.core.Diag.status.value = "Поднимаю туннель…"
            val cfg = writeConfig(settings.ipv6)
            Logger.log(TAG, "tun2socks конфиг:\n${cfg.readText()}")
            val ok = TProxyService.TProxyStartService(cfg.absolutePath, fd.fd)
            Logger.log(TAG, "TProxyStartService -> $ok, запущен=${TProxyService.TProxyIsRunning()}")
            check(ok) { "tun2socks start failed" }
            app.obhod.core.Diag.status.value = "Подключено"
            Logger.log(TAG, "туннель поднят")
            startStatsLogging()
        } catch (t: Throwable) {
            Logger.log(TAG, "старт туннеля упал", t)
            app.obhod.core.Diag.status.value = "Ошибка: ${t.message}"
            stop()
        }
    }

    /** Periodically logs tunnel counters so a stalled transfer is visible in the log. */
    private fun startStatsLogging() {
        Thread {
            while (TProxyService.TProxyIsRunning()) {
                runCatching {
                    val s = TProxyService.TProxyGetStats()
                    Logger.log("stats", "↑${s.getOrElse(1){0}}B/${s.getOrElse(0){0}}pkt  ↓${s.getOrElse(3){0}}B/${s.getOrElse(2){0}}pkt  proxyAlive=${app.obhod.core.Diag.proxyAlive.value}")
                }
                Thread.sleep(5000)
            }
        }.apply { isDaemon = true }.start()
    }

    /** Checks the local ByeDPI SOCKS5 proxy is actually listening. */
    private fun probeProxy() {
        Thread {
            repeat(10) {
                try {
                    java.net.Socket().use {
                        it.connect(java.net.InetSocketAddress(PROXY_HOST, PROXY_PORT), 500)
                    }
                    app.obhod.core.Diag.proxyAlive.value = true
                    Logger.log(TAG, "прокси 127.0.0.1:$PROXY_PORT отвечает (попытка ${it + 1})")
                    return@Thread
                } catch (_: Throwable) {
                    app.obhod.core.Diag.proxyAlive.value = false
                    if (it == 9) Logger.log(TAG, "прокси 127.0.0.1:$PROXY_PORT НЕ отвечает после 10 попыток")
                    Thread.sleep(300)
                }
            }
        }.apply { isDaemon = true }.start()
    }

    private fun stop() {
        Logger.log(TAG, "остановка туннеля")
        runCatching { TProxyService.TProxyStopService() }
        runCatching { byeDpi.stop() }
        runCatching { tun?.close() }
        tun = null
        app.obhod.core.Diag.proxyAlive.value = false
        if (app.obhod.core.Diag.status.value == "Подключено") app.obhod.core.Diag.status.value = "Отключено"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
        stopSelf()
    }

    override fun onRevoke() { stop() }
    override fun onDestroy() { stop(); super.onDestroy() }

    private fun writeConfig(ipv6: Boolean): File {
        val yaml = """
            tunnel:
              mtu: $MTU
            socks5:
              address: '$PROXY_HOST'
              port: $PROXY_PORT
              udp: 'udp'
            misc:
              task-stack-size: 20480
              log-level: warn
        """.trimIndent()
        return File(cacheDir, "tun2socks.yaml").apply { writeText(yaml) }
    }

    private fun activityIntent(): PendingIntent {
        val i = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.tunnel_notification_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stopPending = PendingIntent.getService(
            this, 1, Intent(this, ObhodVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("Обход активен")
            .setContentText("Локальный туннель, трафик не покидает устройство")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(activityIntent())
            .addAction(Notification.Action.Builder(null, "Стоп", stopPending).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        private const val TAG = "ObhodVpn"
        private const val CHANNEL = "tunnel"
        private const val NOTIF_ID = 42
        private const val MTU = 8500
        const val PROXY_HOST = "127.0.0.1"
        const val PROXY_PORT = 1080
        const val ACTION_STOP = "app.obhod.STOP"

        fun isRunning(): Boolean = runCatching { TProxyService.TProxyIsRunning() }.getOrDefault(false)
    }
}
