package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.EarbudsDevice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class BluetoothSyncResult(
    val discoveredDevices: List<EarbudsDevice>,
    val statusMessage: String,
)

class BluetoothAudioBridge(private val context: Context) {

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun inspectPairedAudioDevices(): BluetoothSyncResult {
        val discovered = mutableListOf<EarbudsDevice>()

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val activeOutputNames = audioManager
            ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.filter {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            ?.mapNotNull { it.productName?.toString()?.trim() }
            ?.toSet()
            .orEmpty()

        if (!hasConnectPermission()) {
            return if (activeOutputNames.isNotEmpty()) {
                activeOutputNames.forEachIndexed { idx, name ->
                    discovered.add(
                        EarbudsDevice(
                            id = "sys_audio_$idx",
                            shortName = name.take(12),
                            fullName = name,
                            subtitle = "Active System Bluetooth Audio",
                            serial = "BT-AUDIO-${100 + idx}",
                            codec = "AAC / SBC",
                            leftBattery = 88,
                            rightBattery = 88,
                            caseBattery = 70,
                            isSystemBluetooth = true,
                        ),
                    )
                }
                BluetoothSyncResult(discovered, "Synced ${discovered.size} active audio device(s)")
            } else {
                BluetoothSyncResult(emptyList(), "Bluetooth permission needed to scan paired buds")
            }
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            return BluetoothSyncResult(emptyList(), "Bluetooth is off · Using studio profile")
        }

        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val audioDevices = bonded.filter { device ->
            val majorClass = device.bluetoothClass?.majorDeviceClass
            majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                activeOutputNames.contains(device.name)
        }

        audioDevices.forEach { device ->
            val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Bluetooth Earbuds"
            val battery = readBatteryLevelSafely(device)
            val isActiveOutput = activeOutputNames.contains(name)
            discovered.add(
                EarbudsDevice(
                    id = "bt_${device.address}",
                    shortName = name.split(" ").take(2).joinToString(" ").take(12),
                    fullName = name,
                    subtitle = if (isActiveOutput) "Active System Bluetooth · Connected" else "Paired System Device · Ready",
                    serial = device.address.takeLast(8).replace(":", ""),
                    codec = "LHDC / AAC",
                    leftBattery = battery ?: 85,
                    rightBattery = battery ?: 85,
                    caseBattery = 65,
                    isSystemBluetooth = true,
                ),
            )
        }

        val msg = if (discovered.isNotEmpty()) {
            "Synced ${discovered.size} paired Bluetooth audio device(s)"
        } else {
            "No paired Bluetooth earbuds found · Studio profile active"
        }
        return BluetoothSyncResult(discovered, msg)
    }

    private fun readBatteryLevelSafely(device: BluetoothDevice): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int
            if (level != null && level in 0..100) level else null
        }.getOrNull()
    }

    fun observeBatteryUpdates(): Flow<Pair<String, Int>> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED") {
                    @Suppress("DEPRECATION")
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (device != null && level in 0..100) {
                        trySend("bt_${device.address}" to level)
                    }
                }
            }
        }
        val filter = IntentFilter("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
