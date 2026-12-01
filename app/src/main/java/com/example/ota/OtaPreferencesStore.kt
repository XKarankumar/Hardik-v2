package com.example.ota

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.otaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "audio_os_ota_prefs",
)

data class PersistedOtaState(
    val autoUpdateEnabled: Boolean = true,
    val checkInterval: OtaCheckInterval = OtaCheckInterval.DAILY,
    val manifestUrlOverride: String = "",
    val lastCheckEpochMs: Long = 0L,
    val lastSuccessfulCheckEpochMs: Long = 0L,
    val cachedManifestJson: String = "",
    val lastNotifiedVersionCode: Long = 0L,
    val snoozedVersionCode: Long = 0L,
    val snoozedUntilEpochMs: Long = 0L,
    val rolloutSeed: String = "",
    val updateHistory: List<OtaHistoryEntry> = emptyList(),
)

class OtaPreferencesStore(private val context: Context) {

    private object Keys {
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("ota_auto_update_enabled")
        val CHECK_INTERVAL = stringPreferencesKey("ota_check_interval")
        val MANIFEST_URL_OVERRIDE = stringPreferencesKey("ota_manifest_url_override")
        val LAST_CHECK_MS = longPreferencesKey("ota_last_check_ms")
        val LAST_SUCCESS_MS = longPreferencesKey("ota_last_success_ms")
        val CACHED_MANIFEST_JSON = stringPreferencesKey("ota_cached_manifest_json")
        val LAST_NOTIFIED_VERSION = longPreferencesKey("ota_last_notified_version")
        val SNOOZED_VERSION = longPreferencesKey("ota_snoozed_version")
        val SNOOZED_UNTIL_MS = longPreferencesKey("ota_snoozed_until_ms")
        val ROLLOUT_SEED = stringPreferencesKey("ota_rollout_seed")
        val UPDATE_HISTORY_JSON = stringPreferencesKey("ota_update_history_json")
    }

    val stateFlow: Flow<PersistedOtaState> = context.otaDataStore.data.map { prefs ->
        PersistedOtaState(
            autoUpdateEnabled = prefs[Keys.AUTO_UPDATE_ENABLED] ?: true,
            checkInterval = prefs[Keys.CHECK_INTERVAL]?.let {
                runCatching { OtaCheckInterval.valueOf(it) }.getOrNull()
            } ?: OtaCheckInterval.DAILY,
            manifestUrlOverride = prefs[Keys.MANIFEST_URL_OVERRIDE] ?: "",
            lastCheckEpochMs = prefs[Keys.LAST_CHECK_MS] ?: 0L,
            lastSuccessfulCheckEpochMs = prefs[Keys.LAST_SUCCESS_MS] ?: 0L,
            cachedManifestJson = prefs[Keys.CACHED_MANIFEST_JSON] ?: "",
            lastNotifiedVersionCode = prefs[Keys.LAST_NOTIFIED_VERSION] ?: 0L,
            snoozedVersionCode = prefs[Keys.SNOOZED_VERSION] ?: 0L,
            snoozedUntilEpochMs = prefs[Keys.SNOOZED_UNTIL_MS] ?: 0L,
            rolloutSeed = prefs[Keys.ROLLOUT_SEED] ?: "",
            updateHistory = parseHistory(prefs[Keys.UPDATE_HISTORY_JSON]),
        )
    }

    suspend fun getOrCreateRolloutSeed(): String {
        val current = stateFlow.first().rolloutSeed
        if (current.isNotBlank()) return current
        val created = UUID.randomUUID().toString()
        context.otaDataStore.edit { it[Keys.ROLLOUT_SEED] = created }
        return created
    }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        context.otaDataStore.edit { it[Keys.AUTO_UPDATE_ENABLED] = enabled }
    }

    suspend fun setCheckInterval(interval: OtaCheckInterval) {
        context.otaDataStore.edit { it[Keys.CHECK_INTERVAL] = interval.name }
    }

    suspend fun setManifestUrlOverride(url: String) {
        context.otaDataStore.edit { it[Keys.MANIFEST_URL_OVERRIDE] = url.trim() }
    }

    suspend fun recordCheckAttempt(epochMs: Long) {
        context.otaDataStore.edit { it[Keys.LAST_CHECK_MS] = epochMs }
    }

    suspend fun recordSuccessfulCheck(epochMs: Long, manifest: OtaManifest) {
        val json = OtaManifestParser.serialize(manifest)
        context.otaDataStore.edit {
            it[Keys.LAST_CHECK_MS] = epochMs
            it[Keys.LAST_SUCCESS_MS] = epochMs
            it[Keys.CACHED_MANIFEST_JSON] = json
        }
    }

    suspend fun markVersionNotified(versionCode: Long) {
        context.otaDataStore.edit { it[Keys.LAST_NOTIFIED_VERSION] = versionCode }
    }

    suspend fun snoozeVersion(versionCode: Long, snoozeUntilEpochMs: Long) {
        context.otaDataStore.edit {
            it[Keys.SNOOZED_VERSION] = versionCode
            it[Keys.SNOOZED_UNTIL_MS] = snoozeUntilEpochMs
        }
    }

    suspend fun appendHistory(entry: OtaHistoryEntry) {
        context.otaDataStore.edit { prefs ->
            val current = parseHistory(prefs[Keys.UPDATE_HISTORY_JSON])
            val updated = (listOf(entry) + current).take(20)
            prefs[Keys.UPDATE_HISTORY_JSON] = serializeHistory(updated)
        }
    }

    fun resolveEffectiveManifestUrl(persisted: PersistedOtaState): String {
        val override = persisted.manifestUrlOverride.trim()
        if (override.isNotEmpty()) return override
        val builtIn = BuildConfig.OTA_MANIFEST_URL.trim()
        return if (builtIn == "MY_OTA_MANIFEST_URL") "" else builtIn
    }

    private fun parseHistory(raw: String?): List<OtaHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        OtaHistoryEntry(
                            timestampEpochMs = obj.getLong("ts"),
                            versionName = obj.getString("versionName"),
                            versionCode = obj.getLong("versionCode"),
                            outcome = obj.getString("outcome"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeHistory(entries: List<OtaHistoryEntry>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("ts", entry.timestampEpochMs)
                    put("versionName", entry.versionName)
                    put("versionCode", entry.versionCode)
                    put("outcome", entry.outcome)
                },
            )
        }
        return arr.toString()
    }
}
