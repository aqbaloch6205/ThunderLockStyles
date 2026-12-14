package com.thunder.lockstyles.data.source

import android.content.Context
import android.content.SharedPreferences
import android.util.AtomicFile
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Thunder Lock Styles <-> Thunder Lock Engine link.
 *
 * Port note: XMorphClock (by DrDisagree) pushed settings to its Xposed module through libxposed remote preferences.
 * Thunder has no Xposed layer: the engine lives in the ROM's framework dex and reads everything from
 * [RemotePrefsProvider] (a mirror SharedPreferences file plus a shared files folder). This object keeps the
 * original call surface (edit / readString / writeFile / deleteFile) but writes only to that mirror and pings
 * `content://com.thunder.lockstyles.prefs/changed/<key>` so the engine re-reads.
 */
object RemoteLinkSource {

    private val bindListeners = CopyOnWriteArrayList<() -> Unit>()
    private var registered = false
    private var mirror: SharedPreferences? = null
    private var sharedDir: File? = null
    private var mirrorListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var appContext: Context? = null

    @Synchronized
    fun init(context: Context) {
        if (registered) return
        registered = true
        val app = context.applicationContext
        appContext = app
        sharedDir = RemotePrefsContract.sharedDir(app)
        val prefs = app.getSharedPreferences(RemotePrefsContract.MIRROR, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == RemotePrefsContract.COMPLETE_MARKER) return@OnSharedPreferenceChangeListener
            runCatching { app.contentResolver.notifyChange(RemotePrefsContract.changedUri(key), null) }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        mirror = prefs
        mirrorListener = listener
        // The mirror is always local, so there is nothing to wait for: the provider is complete from the start.
        if (!prefs.getBoolean(RemotePrefsContract.COMPLETE_MARKER, false)) {
            prefs.edit().putBoolean(RemotePrefsContract.COMPLETE_MARKER, true).apply()
        }
        bindListeners.forEach { it() }
    }

    /** Runs [listener] once the link is ready (immediately when it already is). */
    fun addBindListener(listener: () -> Unit) {
        bindListeners += listener
        if (registered) listener()
    }

    fun edit(block: (SharedPreferences.Editor) -> Unit) {
        mirror?.edit()?.also(block)?.apply()
    }

    fun readString(key: String): String? = mirror?.getString(key, null)

    fun writeFile(name: String, block: (OutputStream) -> Unit): Boolean {
        val local = sharedFile(name) ?: return false
        val stream = try {
            local.startWrite()
        } catch (_: Throwable) {
            return false
        }
        return try {
            block(stream)
            local.finishWrite(stream)
            runCatching { appContextNotify(name) }
            true
        } catch (_: Throwable) {
            local.failWrite(stream)
            false
        }
    }

    fun deleteFile(name: String) {
        runCatching { sharedFile(name)?.delete() }
        runCatching { appContextNotify(name) }
    }

    private fun appContextNotify(name: String) {
        appContext?.contentResolver?.notifyChange(RemotePrefsContract.fileUri(name), null)
    }

    private fun sharedFile(name: String): AtomicFile? {
        val dir = sharedDir ?: return null
        if (!dir.isDirectory && !dir.mkdirs()) return null
        return AtomicFile(File(dir, name))
    }
}
