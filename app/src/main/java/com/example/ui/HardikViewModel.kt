package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.BudRingPlayer
import com.example.bluetooth.BluetoothAudioBridge
import com.example.data.AncDepth
import com.example.data.CalibrationState
import com.example.data.EqPreset
import com.example.data.FitTestResult
import com.example.data.HardikPreferencesRepository
import com.example.data.HardikUiState
import com.example.data.ListeningMode
import com.example.data.RingSide
import com.example.data.SpatialStage
import com.example.data.ThemeMode
import com.example.data.TouchAction
import com.example.data.TouchGesture
import com.example.data.defaultEarbudsDevices
import com.example.ota.OtaCheckInterval
import com.example.ota.OtaManagerState
import com.example.ota.OtaUpdateManager
import android.app.Activity
import android.content.Intent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HardikViewModel(
    private val prefsRepo: HardikPreferencesRepository,
    private val ringPlayer: BudRingPlayer,
    private val bluetoothBridge: BluetoothAudioBridge,
    private val otaManager: OtaUpdateManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HardikUiState())
    val uiState: StateFlow<HardikUiState> = _uiState.asStateFlow()

    val appOtaState: StateFlow<OtaManagerState> = otaManager.state

    private var pairingJob: Job? = null
    private var otaJob: Job? = null
    private var fitJob: Job? = null
    private var calibrationJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { saved ->
                _uiState.update { current ->
                    val ota = if (saved.otaInstalled) {
                        current.otaState.copy(
                            currentVersion = "v2.5.0",
                            isInstalled = true,
                            isInstalling = false,
                            progressPercent = 100,
                        )
                    } else {
                        current.otaState
                    }
                    val validDeviceId = if (current.devices.any { it.id == saved.selectedDeviceId }) {
                        saved.selectedDeviceId
                    } else {
                        current.devices.first().id
                    }
                    current.copy(
                        themeMode = saved.themeMode,
                        selectedDeviceId = validDeviceId,
                        listeningMode = saved.listeningMode,
                        ancDepth = saved.ancDepth,
                        customAncDb = saved.customAncDb,
                        vocalEnhancement = saved.vocalEnhancement,
                        windNoiseReduction = saved.windNoiseReduction,
                        conversationAwareness = saved.conversationAwareness,
                        spatialAudioEnabled = saved.spatialAudioEnabled,
                        spatialStage = saved.spatialStage,
                        dynamicHeadTracking = saved.dynamicHeadTracking,
                        eqPreset = saved.eqPreset,
                        customEqGains = saved.customEqGains,
                        gestureMappings = saved.gestureMappings,
                        multipointEnabled = saved.multipointEnabled,
                        otaState = ota,
                    )
                }
            }
        }
        observeRealTimeBatteryTelemetry()
        otaManager.initializeScheduleAndAutoCheck()
    }

    private fun observeRealTimeBatteryTelemetry() {
        viewModelScope.launch {
            bluetoothBridge.observeBatteryUpdates().collect { (deviceId, level) ->
                _uiState.update { state ->
                    val updatedDevices = state.devices.map { dev ->
                        if (dev.id == deviceId) {
                            dev.copy(leftBattery = level, rightBattery = level)
                        } else {
                            dev
                        }
                    }
                    state.copy(devices = updatedDevices)
                }
            }
        }

        viewModelScope.launch {
            var tickCount = 0
            while (true) {
                delay(12_000L)
                tickCount++
                val state = _uiState.value
                if (!state.isPaired) continue

                val active = state.activeDevice
                if (active.isSystemBluetooth && bluetoothBridge.hasConnectPermission()) {
                    val synced = bluetoothBridge.inspectPairedAudioDevices().discoveredDevices
                    val fresh = synced.firstOrNull { it.id == active.id }
                    if (fresh != null) {
                        _uiState.update { curr ->
                            curr.copy(
                                devices = curr.devices.map { if (it.id == fresh.id) fresh else it },
                            )
                        }
                        continue
                    }
                }

                // Live telemetry drain tracking when ANC / Spatial Audio are active
                val highDrain = state.listeningMode == ListeningMode.ANC || state.spatialAudioEnabled
                val shouldTickLeft = tickCount % (if (highDrain) 2 else 3) == 0
                val shouldTickRight = tickCount % (if (highDrain) 2 else 3) == 1
                if (shouldTickLeft || shouldTickRight) {
                    _uiState.update { curr ->
                        val updated = curr.devices.map { dev ->
                            if (dev.id != curr.selectedDeviceId) {
                                dev
                            } else {
                                val nextL = if (shouldTickLeft && dev.leftBattery > 12) dev.leftBattery - 1 else dev.leftBattery
                                val nextR = if (shouldTickRight && dev.rightBattery > 12) dev.rightBattery - 1 else dev.rightBattery
                                dev.copy(leftBattery = nextL, rightBattery = nextR)
                            }
                        }
                        curr.copy(devices = updated)
                    }
                }
            }
        }
    }

    fun cycleThemeMode() {
        val next = _uiState.value.themeMode.next()
        _uiState.update { it.copy(themeMode = next) }
        viewModelScope.launch { prefsRepo.saveThemeMode(next) }
    }

    fun selectDevice(deviceId: String) {
        _uiState.update { it.copy(selectedDeviceId = deviceId, isPaired = true) }
        viewModelScope.launch { prefsRepo.saveSelectedDevice(deviceId) }
        replayConnectAnimation()
    }

    fun replayConnectAnimation() {
        pairingJob?.cancel()
        pairingJob = viewModelScope.launch {
            _uiState.update { it.copy(isPairingAnimating = true) }
            delay(1000)
            _uiState.update { it.copy(isPairingAnimating = false, isPaired = true) }
        }
    }

    fun syncBluetoothAudioDevices() {
        val result = bluetoothBridge.inspectPairedAudioDevices()
        val combined = (defaultEarbudsDevices() + result.discoveredDevices).distinctBy { it.id }
        val newSelected = result.discoveredDevices.firstOrNull()?.id ?: _uiState.value.selectedDeviceId
        _uiState.update {
            it.copy(
                devices = combined,
                selectedDeviceId = newSelected,
                bluetoothSyncMessage = result.statusMessage,
            )
        }
        if (result.discoveredDevices.isNotEmpty()) {
            replayConnectAnimation()
        }
    }

    fun hasBluetoothPermission(): Boolean = bluetoothBridge.hasConnectPermission()

    fun setListeningMode(mode: ListeningMode) {
        _uiState.update { it.copy(listeningMode = mode) }
        viewModelScope.launch { prefsRepo.saveListeningMode(mode) }
    }

    fun setAncDepth(depth: AncDepth) {
        val db = depth.defaultDb
        _uiState.update {
            it.copy(
                listeningMode = ListeningMode.ANC,
                ancDepth = depth,
                customAncDb = db,
            )
        }
        viewModelScope.launch {
            prefsRepo.saveListeningMode(ListeningMode.ANC)
            prefsRepo.saveAncDepth(depth, db)
        }
    }

    fun setCustomAncDb(db: Int) {
        val clamped = db.coerceIn(15, 49)
        _uiState.update {
            it.copy(
                listeningMode = ListeningMode.ANC,
                customAncDb = clamped,
            )
        }
        viewModelScope.launch { prefsRepo.saveCustomAncDb(clamped) }
    }

    fun toggleVocalEnhancement(enabled: Boolean) {
        _uiState.update { it.copy(vocalEnhancement = enabled) }
        viewModelScope.launch { prefsRepo.saveVocalEnhancement(enabled) }
    }

    fun toggleWindNoiseReduction(enabled: Boolean) {
        _uiState.update { it.copy(windNoiseReduction = enabled) }
        viewModelScope.launch { prefsRepo.saveWindNoiseReduction(enabled) }
    }

    fun toggleConversationAwareness(enabled: Boolean) {
        _uiState.update { it.copy(conversationAwareness = enabled) }
        viewModelScope.launch { prefsRepo.saveConversationAwareness(enabled) }
    }

    fun toggleSpatialAudio(enabled: Boolean) {
        _uiState.update { it.copy(spatialAudioEnabled = enabled) }
        viewModelScope.launch { prefsRepo.saveSpatialAudio(enabled) }
    }

    fun setSpatialStage(stage: SpatialStage) {
        _uiState.update { it.copy(spatialStage = stage) }
        viewModelScope.launch { prefsRepo.saveSpatialStage(stage) }
    }

    fun toggleDynamicHeadTracking(enabled: Boolean) {
        _uiState.update { it.copy(dynamicHeadTracking = enabled) }
        viewModelScope.launch { prefsRepo.saveDynamicHeadTracking(enabled) }
    }

    fun selectEqPreset(preset: EqPreset) {
        val gains = preset.gains
        _uiState.update { it.copy(eqPreset = preset, customEqGains = gains) }
        viewModelScope.launch { prefsRepo.saveEq(preset, gains) }
    }

    fun updateEqBand(index: Int, gain: Float) {
        val updated = _uiState.value.customEqGains.toMutableList()
        if (index in updated.indices) {
            updated[index] = gain.coerceIn(0.15f, 1.0f)
            _uiState.update { it.copy(eqPreset = EqPreset.CUSTOM, customEqGains = updated) }
            viewModelScope.launch { prefsRepo.saveEq(EqPreset.CUSTOM, updated) }
        }
    }

    fun cycleGestureAction(gesture: TouchGesture) {
        val currentMap = _uiState.value.gestureMappings.toMutableMap()
        val currentAction = currentMap[gesture] ?: TouchAction.PLAY_PAUSE
        val allActions = TouchAction.entries
        val nextAction = allActions[(allActions.indexOf(currentAction) + 1) % allActions.size]
        currentMap[gesture] = nextAction
        _uiState.update { it.copy(gestureMappings = currentMap) }
        viewModelScope.launch { prefsRepo.saveGestures(currentMap) }
    }

    fun toggleMultipoint(enabled: Boolean) {
        _uiState.update { it.copy(multipointEnabled = enabled) }
        viewModelScope.launch { prefsRepo.saveMultipointEnabled(enabled) }
    }

    fun switchActiveMultipointDevice(deviceId: String) {
        _uiState.update { state ->
            val updated = state.multipointDevices.map { device ->
                val active = device.id == deviceId
                device.copy(
                    isActive = active,
                    codecOrStatus = if (active) "Active Audio · LHDC 5.0" else "Standby · Ready to switch",
                )
            }
            state.copy(multipointDevices = updated)
        }
    }

    fun toggleRingBud(side: RingSide) {
        val current = _uiState.value.ringingSide
        if (current == side) {
            ringPlayer.stop()
            _uiState.update {
                it.copy(
                    ringingSide = RingSide.NONE,
                    deviceActionStatus = "Ready",
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    ringingSide = side,
                    deviceActionStatus = "Ringing ${if (side == RingSide.LEFT) "Left" else "Right"} Bud...",
                )
            }
            ringPlayer.startRinging(side) {
                _uiState.update {
                    it.copy(
                        ringingSide = RingSide.NONE,
                        deviceActionStatus = "Ready",
                    )
                }
            }
        }
    }

    fun runEarTipFitTest() {
        fitJob?.cancel()
        fitJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    fitTestResult = FitTestResult.TESTING,
                    deviceActionStatus = "Testing seal...",
                )
            }
            ringPlayer.playCalibrationChime()
            delay(1100)
            _uiState.update {
                it.copy(
                    fitTestResult = FitTestResult.OPTIMAL,
                    deviceActionStatus = "Fit Passed",
                )
            }
        }
    }

    fun runEarCanalCalibration() {
        calibrationJob?.cancel()
        calibrationJob = viewModelScope.launch {
            _uiState.update { it.copy(calibrationState = CalibrationState.RUNNING) }
            ringPlayer.playCalibrationChime()
            delay(1100)
            _uiState.update {
                it.copy(
                    calibrationState = CalibrationState.CALIBRATED,
                    customAncDb = 49,
                    ancDepth = AncDepth.ADAPTIVE,
                    listeningMode = ListeningMode.ANC,
                )
            }
            prefsRepo.saveAncDepth(AncDepth.ADAPTIVE, 49)
        }
    }

    fun installOtaUpdate() {
        val state = _uiState.value.otaState
        if (state.isInstalling || state.isInstalled) return

        otaJob?.cancel()
        otaJob = viewModelScope.launch {
            _uiState.update {
                it.copy(otaState = it.otaState.copy(isInstalling = true, progressPercent = 0))
            }
            for (pct in listOf(20, 45, 70, 90, 100)) {
                delay(320)
                _uiState.update {
                    it.copy(otaState = it.otaState.copy(progressPercent = pct))
                }
            }
            _uiState.update {
                it.copy(
                    otaState = it.otaState.copy(
                        currentVersion = "v2.5.0",
                        isInstalling = false,
                        isInstalled = true,
                        progressPercent = 100,
                    ),
                )
            }
            prefsRepo.saveOtaInstalled(true)
        }
    }

    fun checkFirmwareStatus() {
        val version = if (_uiState.value.otaState.isInstalled) "v2.5.0 is latest" else "v2.5.0 ready in Connect"
        _uiState.update { it.copy(deviceActionStatus = version) }
    }

    fun unpairCurrentDevice() {
        ringPlayer.stop()
        _uiState.update {
            it.copy(
                isPaired = false,
                ringingSide = RingSide.NONE,
                deviceActionStatus = "Unpaired · Reconnect anytime",
            )
        }
    }

    fun reconnectCurrentDevice() {
        _uiState.update { it.copy(deviceActionStatus = "Ready") }
        replayConnectAnimation()
    }

    fun checkAppUpdatesManual() {
        otaManager.checkForUpdates(manual = true)
    }

    fun startOrResumeAppDownload(activity: Activity? = null) {
        otaManager.startOrResumeDownload(activity)
    }

    fun pauseAppDownload() {
        otaManager.pauseDownload()
    }

    fun installVerifiedAppUpdate(activity: Activity? = null) {
        otaManager.installVerifiedUpdate(activity)
    }

    fun remindAppUpdateLater() {
        otaManager.remindMeLater()
    }

    fun unknownSourcesSettingsIntent(): Intent = otaManager.openUnknownAppSourcesSettings()

    fun setAutoAppUpdateEnabled(enabled: Boolean) {
        otaManager.setAutoUpdateEnabled(enabled)
    }

    fun setAppUpdateInterval(interval: OtaCheckInterval) {
        otaManager.setCheckInterval(interval)
    }

    fun saveAppManifestUrl(url: String) {
        otaManager.saveManifestUrl(url)
    }

    fun refreshAppUpdatePermissions() {
        otaManager.refreshPermissionsState()
    }

    override fun onCleared() {
        ringPlayer.stop()
        super.onCleared()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return HardikViewModel(
                prefsRepo = HardikPreferencesRepository(appCtx),
                ringPlayer = BudRingPlayer(),
                bluetoothBridge = BluetoothAudioBridge(appCtx),
                otaManager = OtaUpdateManager(appCtx),
            ) as T
        }
    }
}
