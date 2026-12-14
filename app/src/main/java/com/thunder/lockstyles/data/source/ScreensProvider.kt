package com.thunder.lockstyles.data.source

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import com.thunder.lockstyles.ThunderLockStylesApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** `content://com.thunder.lockstyles.screens`: Thunder Styles calls `apply` (arg = screen json) and `export`. */
class ScreensProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_EXPORT && method != METHOD_APPLY) return super.call(method, arg, extras)
        enforceCaller()
        val bridge = ((context?.applicationContext as? ThunderLockStylesApp) ?: return null).container.screenBridge
        return when (method) {
            METHOD_EXPORT -> Bundle().apply { putString(KEY_SCREEN, runBlocking(Dispatchers.IO) { bridge.export() }) }
            else -> {
                runBlocking(Dispatchers.IO) { bridge.apply(arg) }
                Bundle.EMPTY
            }
        }
    }

    private fun enforceCaller() {
        if (Binder.getCallingUid() == Process.myUid()) return
        if (callingPackage == STYLES_PACKAGE) return
        throw SecurityException("Caller not allowed")
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private companion object {
        const val METHOD_EXPORT = "export"
        const val METHOD_APPLY = "apply"
        const val KEY_SCREEN = "screen"
        const val STYLES_PACKAGE = "com.thunder.styles"
    }
}
