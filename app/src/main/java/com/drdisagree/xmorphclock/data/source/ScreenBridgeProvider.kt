package com.drdisagree.xmorphclock.data.source

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.drdisagree.xmorphclock.XMorphApp
import kotlinx.coroutines.runBlocking

/** Thunder Styles keeps the saved screens; it reads the current one here and writes another one back. */
class ScreenBridgeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (callingPackage != "com.thunder.styles") throw SecurityException("Caller not allowed")
        val container = (context!!.applicationContext as XMorphApp).container
        return runBlocking {
            when (method) {
                "export" -> Bundle().apply { putString("screen", container.exportScreen()) }
                "apply" -> Bundle().apply { putBoolean("ok", arg != null && container.applyScreen(arg)) }
                else -> Bundle()
            }
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
