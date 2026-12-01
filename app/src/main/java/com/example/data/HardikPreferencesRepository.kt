package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hardikDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hardik_audio_prefs",
)

data class PersistedSettings(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val selectedDeviceId: String = "hardik_pro",
    val listeningMode: ListeningMode = ListeningMode.ANC,
    val ancDepth: AncDepth = AncDepth.ADAPTIVE,
    val customAncDb: Int = 49,
    val vocalEnhancement: Boolean = true,
    val windNoiseReduction: Boolean = true,
    val conversationAwareness: Boolean = false,
    val spatialAudioEnabled: Boolean = true,
    val spatialStage: SpatialStage = SpatialStage.CINEMA,
    val dynamicHeadTracking: Boolean = true,
    val eqPreset: EqPreset = EqPreset.BASSWAVE,
    val customEqGains: List<Float> = EqPreset.BASSWAVE.gains,
    val gestureMappings: Map<TouchGesture, TouchAction> = defaultGestureMappings(),
    val multipointEnabled: Boolean = true,
    val otaInstalled: Boolean = false,
)

class HardikPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_DEVICE = stringPreferencesKey("selected_device")
        val LISTENING_MODE = stringPreferencesKey("listening_mode")
        val ANC_DEPTH = stringPreferencesKey("anc_depth")
        val CUSTOM_ANC_DB = intPreferencesKey("custom_anc_db")
        val VOCAL_ENHANCEMENT = booleanPreferencesKey("vocal_enhancement")
        val WIND_NOISE_REDUCTION = booleanPreferencesKey("wind_noise_reduction")
        val CONVERSATION_AWARENESS = booleanPreferencesKey("conversation_awareness")
        val SPATIAL_AUDIO_ENABLED = booleanPreferencesKey("spatial_audio_enabled")
        val SPATIAL_STAGE = stringPreferencesKey("spatial_stage")
        val DYNAMIC_HEAD_TRACKING = booleanPreferencesKey("dynamic_head_tracking")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val CUSTOM_EQ_GAINS = stringPreferencesKey("custom_eq_gains")
        val GESTURE_MAPPINGS = stringPreferencesKey("gesture_mappings")
        val MULTIPOINT_ENABLED = booleanPreferencesKey("multipoint_enabled")
        val OTA_INSTALLED = booleanPreferencesKey("ota_installed")
    }

    val settingsFlow: Flow<PersistedSettings> = context.hardikDataStore.data.map { prefs ->
        PersistedSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.AUTO,
            selectedDeviceId = prefs[Keys.SELECTED_DEVICE] ?: "hardik_pro",
            listeningMode = prefs[Keys.LISTENING_MODE]?.let { runCatching { ListeningMode.valueOf(it) }.getOrNull() } ?: ListeningMode.ANC,
            ancDepth = prefs[Keys.ANC_DEPTH]?.let { runCatching { AncDepth.valueOf(it) }.getOrNull() } ?: AncDepth.ADAPTIVE,
            customAncDb = (prefs[Keys.CUSTOM_ANC_DB] ?: 49).coerceIn(15, 49),
            vocalEnhancement = prefs[Keys.VOCAL_ENHANCEMENT] ?: true,
            windNoiseReduction = prefs[Keys.WIND_NOISE_REDUCTION] ?: true,
            conversationAwareness = prefs[Keys.CONVERSATION_AWARENESS] ?: false,
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: true,
            spatialStage = prefs[Keys.SPATIAL_STAGE]?.let { runCatching { SpatialStage.valueOf(it) }.getOrNull() } ?: SpatialStage.CINEMA,
            dynamicHeadTracking = prefs[Keys.DYNAMIC_HEAD_TRACKING] ?: true,
            eqPreset = prefs[Keys.EQ_PRESET]?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() } ?: EqPreset.BASSWAVE,
            customEqGains = parseGains(prefs[Keys.CUSTOM_EQ_GAINS]) ?: EqPreset.BASSWAVE.gains,
            gestureMappings = parseGestures(prefs[Keys.GESTURE_MAPPINGS]),
            multipointEnabled = prefs[Keys.MULTIPOINT_ENABLED] ?: true,
            otaInstalled = prefs[Keys.OTA_INSTALLED] ?: false,
        )
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.hardikDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveSelectedDevice(deviceId: String) {
        context.hardikDataStore.edit { it[Keys.SELECTED_DEVICE] = deviceId }
    }

    suspend fun saveListeningMode(mode: ListeningMode) {
        context.hardikDataStore.edit { it[Keys.LISTENING_MODE] = mode.name }
    }

    suspend fun saveAncDepth(depth: AncDepth, db: Int) {
        context.hardikDataStore.edit {
            it[Keys.ANC_DEPTH] = depth.name
            it[Keys.CUSTOM_ANC_DB] = db
        }
    }

    suspend fun saveCustomAncDb(db: Int) {
        context.hardikDataStore.edit { it[Keys.CUSTOM_ANC_DB] = db.coerceIn(15, 49) }
    }

    suspend fun saveVocalEnhancement(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.VOCAL_ENHANCEMENT] = enabled }
    }

    suspend fun saveWindNoiseReduction(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.WIND_NOISE_REDUCTION] = enabled }
    }

    suspend fun saveConversationAwareness(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.CONVERSATION_AWARENESS] = enabled }
    }

    suspend fun saveSpatialAudio(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.SPATIAL_AUDIO_ENABLED] = enabled }
    }

    suspend fun saveSpatialStage(stage: SpatialStage) {
        context.hardikDataStore.edit { it[Keys.SPATIAL_STAGE] = stage.name }
    }

    suspend fun saveDynamicHeadTracking(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.DYNAMIC_HEAD_TRACKING] = enabled }
    }

    suspend fun saveEq(preset: EqPreset, gains: List<Float>) {
        context.hardikDataStore.edit {
            it[Keys.EQ_PRESET] = preset.name
            it[Keys.CUSTOM_EQ_GAINS] = gains.joinToString(",")
        }
    }

    suspend fun saveGestures(mappings: Map<TouchGesture, TouchAction>) {
        val serialized = mappings.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }
        context.hardikDataStore.edit { it[Keys.GESTURE_MAPPINGS] = serialized }
    }

    suspend fun saveMultipointEnabled(enabled: Boolean) {
        context.hardikDataStore.edit { it[Keys.MULTIPOINT_ENABLED] = enabled }
    }

    suspend fun saveOtaInstalled(installed: Boolean) {
        context.hardikDataStore.edit { it[Keys.OTA_INSTALLED] = installed }
    }

    private fun parseGains(raw: String?): List<Float>? {
        if (raw.isNullOrBlank()) return null
        val values = raw.split(",").mapNotNull { it.toFloatOrNull()?.coerceIn(0.1f, 1.0f) }
        return if (values.size == 6) values else null
    }

    private fun parseGestures(raw: String?): Map<TouchGesture, TouchAction> {
        val defaults = defaultGestureMappings().toMutableMap()
        if (raw.isNullOrBlank()) return defaults
        raw.split(";").forEach { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) {
                val gesture = runCatching { TouchGesture.valueOf(parts[0]) }.getOrNull()
                val action = runCatching { TouchAction.valueOf(parts[1]) }.getOrNull()
                if (gesture != null && action != null) {
                    defaults[gesture] = action
                }
            }
        }
        return defaults
    }
}
