package com.example.data

enum class ThemeMode(val label: String) {
    AUTO("Auto"),
    LIGHT("White"),
    DARK("Black");

    fun next(): ThemeMode = when (this) {
        AUTO -> LIGHT
        LIGHT -> DARK
        DARK -> AUTO
    }
}

enum class ListeningMode(val label: String) {
    ANC("ANC"),
    OFF("Off"),
    TRANSPARENT("Transparent"),
}

enum class AncDepth(val label: String, val defaultDb: Int, val description: String) {
    ADAPTIVE("Adaptive", 49, "Automatically tunes cancellation to your surroundings."),
    MAX("Max", 49, "Full -49 dB isolation for flights, metro, and traffic."),
    MODERATE("Moderate", 32, "Balanced -32 dB reduction for cafes and open offices."),
    MILD("Mild", 20, "Gentle -20 dB hush for quiet rooms without ear pressure."),
}

enum class SpatialStage(val label: String) {
    CINEMA("Cinema"),
    STUDIO("Studio"),
    CONCERT("Concert"),
}

enum class EqPreset(val label: String, val displayName: String, val gains: List<Float>) {
    BASSWAVE("BassWave", "BassWave +2", listOf(0.85f, 0.72f, 0.48f, 0.58f, 0.70f, 0.80f)),
    BALANCED("Balanced", "Balanced", listOf(0.55f, 0.58f, 0.60f, 0.62f, 0.60f, 0.58f)),
    SERENADE("Serenade", "Serenade", listOf(0.45f, 0.55f, 0.78f, 0.84f, 0.72f, 0.54f)),
    BOLD("Bold", "Bold", listOf(0.82f, 0.68f, 0.52f, 0.74f, 0.82f, 0.88f)),
    CUSTOM("Custom", "Custom 6-Band", listOf(0.70f, 0.62f, 0.54f, 0.60f, 0.68f, 0.74f)),
}

enum class TouchGesture(val label: String) {
    SINGLE_TAP("Single Tap"),
    DOUBLE_TAP_LEFT("Double Tap (Left)"),
    DOUBLE_TAP_RIGHT("Double Tap (Right)"),
    TRIPLE_TAP("Triple Tap"),
    TOUCH_HOLD("Touch & Hold"),
}

enum class TouchAction(val label: String) {
    PLAY_PAUSE("Play / Pause"),
    PREVIOUS_TRACK("Previous Track"),
    NEXT_TRACK("Next Track"),
    VOICE_ASSISTANT("Voice Assistant"),
    CYCLE_ANC("Cycle ANC / Transparent"),
    LOW_LATENCY("Toggle Game Mode"),
}

enum class RingSide {
    NONE,
    LEFT,
    RIGHT,
}

enum class FitTestResult(val label: String) {
    IDLE("Ready"),
    TESTING("Testing acoustic seal..."),
    OPTIMAL("Seal Optimal · L & R Good Fit"),
}

enum class CalibrationState(val label: String) {
    IDLE("Run Ear Canal Calibration"),
    RUNNING("Measuring ear canal acoustics..."),
    CALIBRATED("Calibrated · Optimal Seal"),
}

data class EarbudsDevice(
    val id: String,
    val shortName: String,
    val fullName: String,
    val subtitle: String,
    val serial: String,
    val codec: String,
    val leftBattery: Int,
    val rightBattery: Int,
    val caseBattery: Int,
    val isSystemBluetooth: Boolean = false,
)

data class MultipointDevice(
    val id: String,
    val name: String,
    val codecOrStatus: String,
    val isActive: Boolean,
)

data class OtaUpdateState(
    val currentVersion: String = "v2.4.2",
    val targetVersion: String = "v2.5.0",
    val sizeMb: String = "14.2 MB",
    val isInstalling: Boolean = false,
    val progressPercent: Int = 0,
    val isInstalled: Boolean = false,
)

data class HardikUiState(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val devices: List<EarbudsDevice> = defaultEarbudsDevices(),
    val selectedDeviceId: String = "hardik_pro",
    val isPairingAnimating: Boolean = false,
    val isPaired: Boolean = true,
    val listeningMode: ListeningMode = ListeningMode.ANC,
    val ancDepth: AncDepth = AncDepth.ADAPTIVE,
    val customAncDb: Int = 49,
    val ambientDb: Int = 68,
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
    val multipointDevices: List<MultipointDevice> = defaultMultipointDevices(),
    val ringingSide: RingSide = RingSide.NONE,
    val fitTestResult: FitTestResult = FitTestResult.IDLE,
    val calibrationState: CalibrationState = CalibrationState.IDLE,
    val otaState: OtaUpdateState = OtaUpdateState(),
    val deviceActionStatus: String = "Ready",
    val bluetoothSyncMessage: String? = null,
) {
    val activeDevice: EarbudsDevice
        get() = devices.firstOrNull { it.id == selectedDeviceId } ?: devices.first()

    val effectiveAttenuationDb: Int
        get() = when (listeningMode) {
            ListeningMode.ANC -> customAncDb
            ListeningMode.OFF -> 14
            ListeningMode.TRANSPARENT -> 0
        }

    val effectiveInEarDb: Int
        get() = when (listeningMode) {
            ListeningMode.ANC -> (ambientDb - customAncDb).coerceAtLeast(12)
            ListeningMode.OFF -> (ambientDb - 14).coerceAtLeast(24)
            ListeningMode.TRANSPARENT -> ambientDb
        }
}

fun defaultEarbudsDevices(): List<EarbudsDevice> = listOf(
    EarbudsDevice(
        id = "hardik_pro",
        shortName = "Hardik Pro",
        fullName = "Hardik Nord 3 Pro",
        subtitle = "Starry Graphite · Dual-Device Ready",
        serial = "HN3P-8842-IN",
        codec = "LHDC 5.0",
        leftBattery = 86,
        rightBattery = 84,
        caseBattery = 62,
    ),
    EarbudsDevice(
        id = "nord_3_pro",
        shortName = "Nord 3 Pro",
        fullName = "OnePlus Nord 3 Pro",
        subtitle = "Obsidian Matte · Spatial Ready",
        serial = "ON3P-4410-IN",
        codec = "LHDC 5.0",
        leftBattery = 92,
        rightBattery = 90,
        caseBattery = 78,
    ),
    EarbudsDevice(
        id = "universal_tws",
        shortName = "Any Buds",
        fullName = "Universal TWS Buds",
        subtitle = "Fast-Pair Profile · Bluetooth 5.4",
        serial = "UTWS-1094-BT",
        codec = "AAC / SBC",
        leftBattery = 75,
        rightBattery = 74,
        caseBattery = 50,
    ),
)

fun defaultGestureMappings(): Map<TouchGesture, TouchAction> = mapOf(
    TouchGesture.SINGLE_TAP to TouchAction.PLAY_PAUSE,
    TouchGesture.DOUBLE_TAP_LEFT to TouchAction.PREVIOUS_TRACK,
    TouchGesture.DOUBLE_TAP_RIGHT to TouchAction.NEXT_TRACK,
    TouchGesture.TRIPLE_TAP to TouchAction.VOICE_ASSISTANT,
    TouchGesture.TOUCH_HOLD to TouchAction.CYCLE_ANC,
)

fun defaultMultipointDevices(): List<MultipointDevice> = listOf(
    MultipointDevice(
        id = "phone",
        name = "OnePlus 13",
        codecOrStatus = "Active Audio · LHDC 5.0",
        isActive = true,
    ),
    MultipointDevice(
        id = "laptop",
        name = "MacBook Pro 14",
        codecOrStatus = "Standby · Ready to switch",
        isActive = false,
    ),
)
