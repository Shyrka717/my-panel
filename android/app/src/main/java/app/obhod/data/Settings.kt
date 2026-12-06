package app.obhod.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.obhod.core.Strategy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "obhod")

data class AppSettings(
    val strategyId: String = Strategy.DEFAULT_ID,
    val customArgs: String = "-s1+sm -r1+sm",
    val licenseKey: String = "",
    val ipv6: Boolean = false,
    val startOnBoot: Boolean = false,
) {
    fun effectiveArgs(): List<String> =
        if (strategyId == Strategy.CUSTOM_ID) app.obhod.core.ByeDpi.parseArgs(customArgs)
        else Strategy.byId(strategyId)?.args ?: Strategy.PRESETS.first().args
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val STRATEGY = stringPreferencesKey("strategy_id")
        val CUSTOM = stringPreferencesKey("custom_args")
        val LICENSE = stringPreferencesKey("license_key")
        val IPV6 = booleanPreferencesKey("ipv6")
        val BOOT = booleanPreferencesKey("start_on_boot")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            strategyId = p[Keys.STRATEGY] ?: Strategy.DEFAULT_ID,
            customArgs = p[Keys.CUSTOM] ?: AppSettings().customArgs,
            licenseKey = p[Keys.LICENSE] ?: "",
            ipv6 = p[Keys.IPV6] ?: false,
            startOnBoot = p[Keys.BOOT] ?: false,
        )
    }

    suspend fun setStrategy(id: String) = context.dataStore.edit { it[Keys.STRATEGY] = id }
    suspend fun setCustomArgs(v: String) = context.dataStore.edit { it[Keys.CUSTOM] = v }
    suspend fun setLicense(v: String) = context.dataStore.edit { it[Keys.LICENSE] = v.trim() }
    suspend fun setIpv6(v: Boolean) = context.dataStore.edit { it[Keys.IPV6] = v }
    suspend fun setStartOnBoot(v: Boolean) = context.dataStore.edit { it[Keys.BOOT] = v }
}
