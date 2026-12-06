package app.obhod

import android.app.Application
import android.os.Build
import app.obhod.core.Logger

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Logger.init(this)
        Logger.log("App", "=== Обход ${BuildConfig.VERSION_NAME} запуск ===")
        Logger.log("App", "Устройство: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        Logger.log("App", "ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            Logger.log("CRASH", "Поток ${t.name}", e)
        }
    }
}
