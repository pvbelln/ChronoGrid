package cn.edu.sjtu.wakeschedule.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.edu.sjtu.wakeschedule.model.ThemeConfig
import cn.edu.sjtu.wakeschedule.model.TimeAxisMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.themeDataStore by preferencesDataStore(name = "wake_theme_prefs")

class ThemePreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val themeKey = stringPreferencesKey("theme_config_json")
    private val syncCacheFile: File
        get() = File(context.filesDir, "widget_theme_snapshot.json")

    val themeFlow: Flow<ThemeConfig> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        if (raw.isNullOrBlank()) {
            ThemeConfig()
        } else {
            runCatching { migrateIfNeeded(json.decodeFromString<ThemeConfig>(raw)) }
                .getOrElse { ThemeConfig() }
        }
    }

    suspend fun saveTheme(config: ThemeConfig) {
        val normalized = config.copy(configVersion = 2)
        val encoded = json.encodeToString(normalized)
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = encoded
        }
        runCatching {
            syncCacheFile.writeText(encoded, Charsets.UTF_8)
        }
    }

    /**
     * 供桌面小组件 BroadcastReceiver / RemoteViewsFactory 快速无阻塞读取当前主题
     */
    fun readThemeSnapshotSync(): ThemeConfig {
        return runCatching {
            if (syncCacheFile.exists()) {
                migrateIfNeeded(json.decodeFromString<ThemeConfig>(syncCacheFile.readText(Charsets.UTF_8)))
            } else {
                ThemeConfig()
            }
        }.getOrElse { ThemeConfig() }
    }

    private fun migrateIfNeeded(config: ThemeConfig): ThemeConfig {
        // v1 默认启用了比例时间轴，升级到 v2 自动切回等高均匀节次网格
        return if (config.configVersion < 2) {
            config.copy(configVersion = 2, timeAxisMode = TimeAxisMode.WAKEUP_CLASSIC)
        } else {
            config
        }
    }
}
