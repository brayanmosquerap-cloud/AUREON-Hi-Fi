package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.example.model.OutputDeviceInfo

class AudioOutputInspector(private val context: Context) {

    /**
     * Queries real Android AudioManager output devices without making unverified bit-perfect claims.
     */
    fun getActiveOutputDevices(): List<OutputDeviceInfo> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return emptyList()

        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return emptyList()

        return devices.mapNotNull { device ->
            val typeLabel = when (device.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> "Salida USB / DAC"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Auriculares con cable"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE Audio"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Altavoces integrados"
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC -> "Salida HDMI"
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Salida de línea"
                else -> return@mapNotNull null
            }

            val name = device.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel
            val isUsb = device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
            val isBt = device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET || device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
            val isWired = device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET

            OutputDeviceInfo(
                name = name,
                typeLabel = typeLabel,
                isUsbDac = isUsb,
                isBluetooth = isBt,
                isWiredHeadset = isWired,
                sampleRatesHz = device.sampleRates?.toList()?.sorted() ?: emptyList(),
            )
        }.distinctBy { "${it.typeLabel}_${it.name}" }
    }
}
