package com.drdisagree.xmorphclock.xposed.data

import android.bluetooth.BluetoothClass
import com.drdisagree.xmorphclock.domain.model.BluetoothKind
import java.util.Locale

internal object BluetoothKinds {

    private const val TYPE_WATCH = "watch"
    private const val TYPE_UNTETHERED = "untethered headset"
    private const val TYPE_HEADSET = "headset"
    private const val TYPE_STYLUS = "stylus"
    private const val TYPE_SPEAKER = "speaker"
    private const val TYPE_CARKIT = "carkit"
    private const val TYPE_HEARING_AID = "hearing aid"
    private const val PERIPHERAL_KEYBOARD = 0x40
    private const val PERIPHERAL_POINTING = 0x80
    private const val PERIPHERAL_MINOR = 0x3C
    private const val PERIPHERAL_JOYSTICK = 0x04
    private const val PERIPHERAL_GAMEPAD = 0x08
    private const val PERIPHERAL_DIGITIZER = 0x14
    private val BUDS = listOf("buds", "pods", "earbud", "tws")

    fun of(type: String?, bluetoothClass: BluetoothClass?, name: String, untethered: Boolean): BluetoothKind {
        typeOf(type)?.let { return it }
        if (untethered) return BluetoothKind.EARBUDS
        val lower = name.lowercase(Locale.ROOT)
        val deviceClass = bluetoothClass?.deviceClass ?: return if (BUDS.any { it in lower }) BluetoothKind.EARBUDS else BluetoothKind.OTHER
        return when (deviceClass) {
            BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES,
            BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
            BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE -> if (BUDS.any { it in lower }) BluetoothKind.EARBUDS else BluetoothKind.HEADPHONES
            BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
            BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
            BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO -> BluetoothKind.SPEAKER
            BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO -> BluetoothKind.CAR
            BluetoothClass.Device.WEARABLE_WRIST_WATCH -> BluetoothKind.WATCH
            else -> majorOf(bluetoothClass, deviceClass, lower)
        }
    }

    private fun majorOf(bluetoothClass: BluetoothClass, deviceClass: Int, name: String): BluetoothKind = when (bluetoothClass.majorDeviceClass) {
        BluetoothClass.Device.Major.PHONE -> BluetoothKind.PHONE
        BluetoothClass.Device.Major.COMPUTER -> BluetoothKind.COMPUTER
        BluetoothClass.Device.Major.WEARABLE -> BluetoothKind.WATCH
        BluetoothClass.Device.Major.AUDIO_VIDEO -> if (BUDS.any { it in name }) BluetoothKind.EARBUDS else BluetoothKind.HEADPHONES
        BluetoothClass.Device.Major.PERIPHERAL -> when {
            deviceClass and PERIPHERAL_KEYBOARD != 0 -> BluetoothKind.KEYBOARD
            deviceClass and PERIPHERAL_POINTING != 0 -> BluetoothKind.MOUSE
            deviceClass and PERIPHERAL_MINOR == PERIPHERAL_JOYSTICK || deviceClass and PERIPHERAL_MINOR == PERIPHERAL_GAMEPAD -> BluetoothKind.GAMEPAD
            deviceClass and PERIPHERAL_MINOR == PERIPHERAL_DIGITIZER -> BluetoothKind.STYLUS
            else -> BluetoothKind.OTHER
        }
        else -> if (BUDS.any { it in name }) BluetoothKind.EARBUDS else BluetoothKind.OTHER
    }

    private fun typeOf(type: String?): BluetoothKind? = when (type?.trim()?.lowercase(Locale.ROOT)) {
        TYPE_WATCH -> BluetoothKind.WATCH
        TYPE_UNTETHERED -> BluetoothKind.EARBUDS
        TYPE_HEADSET -> BluetoothKind.HEADPHONES
        TYPE_STYLUS -> BluetoothKind.STYLUS
        TYPE_SPEAKER -> BluetoothKind.SPEAKER
        TYPE_CARKIT -> BluetoothKind.CAR
        TYPE_HEARING_AID -> BluetoothKind.HEARING_AID
        else -> null
    }
}
