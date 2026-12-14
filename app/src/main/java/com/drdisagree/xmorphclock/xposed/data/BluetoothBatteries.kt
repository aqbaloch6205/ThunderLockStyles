package com.drdisagree.xmorphclock.xposed.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.drdisagree.xmorphclock.domain.model.BluetoothBattery
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import java.lang.reflect.Method
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

@SuppressLint("StaticFieldLeak", "MissingPermission")
internal object BluetoothBatteries {

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val connectedAt = HashMap<String, Long>()
    private var context: Context? = null
    private var registered = false

    @Volatile
    private var enabled = false

    @Volatile
    var devices: List<BluetoothBattery> = emptyList()
        private set

    private val poll = object : Runnable {
        override fun run() {
            mainHandler.removeCallbacks(this)
            if (!enabled || devices.isEmpty()) return
            if (context?.getSystemService(PowerManager::class.java)?.isInteractive == true) read()
            mainHandler.postDelayed(this, POLL_MS)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    addressOf(intent)?.let { synchronized(connectedAt) { connectedAt[it] = SystemClock.elapsedRealtime() } }
                    SETTLE_MS.forEach { delay -> mainHandler.postDelayed({ read() }, delay) }
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> addressOf(intent)?.let { synchronized(connectedAt) { connectedAt.remove(it) } }
            }
            read()
        }
    }

    fun setEnabled(context: Context, value: Boolean) {
        this.context = context.applicationContext ?: context
        if (enabled == value) return
        enabled = value
        if (value) {
            register()
            read()
        } else {
            mainHandler.removeCallbacks(poll)
            if (devices.isNotEmpty()) {
                devices = emptyList()
                notifyChanged()
            }
        }
    }

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    private fun register() {
        val app = context ?: return
        if (registered) return
        registered = true
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_ALIAS_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching { ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_EXPORTED) }
            .onFailure { HookEnv.log("Bluetooth receiver failed", it) }
    }

    private fun read() {
        if (!enabled) return
        val app = context ?: return
        worker.execute {
            val next = runCatching { collect(app) }.onFailure { HookEnv.log("Bluetooth batteries unavailable", it) }.getOrNull() ?: return@execute
            mainHandler.post {
                val wasEmpty = devices.isEmpty()
                if (next != devices) {
                    devices = next
                    notifyChanged()
                }
                if (wasEmpty && next.isNotEmpty()) poll.run()
            }
        }
    }

    private fun collect(context: Context): List<BluetoothBattery> {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        val order = synchronized(connectedAt) { HashMap(connectedAt) }
        return adapter.bondedDevices.orEmpty()
            .filter { device -> IS_CONNECTED?.let { runCatching { it.invoke(device) as? Boolean }.getOrNull() } == true }
            .mapNotNull(::batteryOf)
            .sortedByDescending { order[it.address] ?: 0L }
    }

    private fun batteryOf(device: BluetoothDevice): BluetoothBattery? {
        val left = metadataLevel(device, LEFT_BATTERY)
        val right = metadataLevel(device, RIGHT_BATTERY)
        val case = metadataLevel(device, CASE_BATTERY)
        val level = BATTERY_LEVEL?.let { runCatching { it.invoke(device) as? Int }.getOrNull() }?.takeIf { it in 0..100 }
            ?: metadataLevel(device, MAIN_BATTERY)
        if (level == null && left == null && right == null && case == null) return null
        val name = runCatching { device.alias ?: device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: device.address
        val type = metadata(device, DEVICE_TYPE)
        val bluetoothClass = runCatching { device.bluetoothClass }.getOrNull()
        val untethered = left != null || right != null
        return BluetoothBattery(
            address = device.address,
            name = name,
            kind = BluetoothKinds.of(type, bluetoothClass, name, untethered),
            level = level,
            left = left,
            right = right,
            case = case
        )
    }

    private fun metadataLevel(device: BluetoothDevice, key: Int?): Int? =
        metadata(device, key)?.trim()?.toIntOrNull()?.takeIf { it in 0..100 }

    private fun metadata(device: BluetoothDevice, key: Int?): String? {
        if (key == null) return null
        val method = GET_METADATA ?: return null
        val bytes = runCatching { method.invoke(device, key) as? ByteArray }.getOrNull() ?: return null
        return String(bytes, Charsets.UTF_8).takeIf { it.isNotBlank() }
    }

    private fun addressOf(intent: Intent): String? =
        IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.address

    private fun notifyChanged() {
        listeners.forEach { it() }
    }

    private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val POLL_MS = 60_000L
    private val SETTLE_MS = longArrayOf(2_000L, 6_000L)

    private val IS_CONNECTED: Method? by lazy { method("isConnected") }
    private val BATTERY_LEVEL: Method? by lazy { method("getBatteryLevel") }
    private val GET_METADATA: Method? by lazy { method("getMetadata", Int::class.javaPrimitiveType!!) }

    private val LEFT_BATTERY: Int? by lazy { constant("METADATA_UNTETHERED_LEFT_BATTERY") }
    private val RIGHT_BATTERY: Int? by lazy { constant("METADATA_UNTETHERED_RIGHT_BATTERY") }
    private val CASE_BATTERY: Int? by lazy { constant("METADATA_UNTETHERED_CASE_BATTERY") }
    private val MAIN_BATTERY: Int? by lazy { constant("METADATA_MAIN_BATTERY") }
    private val DEVICE_TYPE: Int? by lazy { constant("METADATA_DEVICE_TYPE") }

    private fun method(name: String, vararg types: Class<*>): Method? =
        runCatching { BluetoothDevice::class.java.getMethod(name, *types) }
            .onFailure { HookEnv.log("BluetoothDevice.$name unavailable", it) }
            .getOrNull()

    private fun constant(name: String): Int? =
        runCatching { BluetoothDevice::class.java.getField(name).getInt(null) }.getOrNull()
}
