package com.thunder.lockstyles.data.source

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import com.thunder.lockstyles.domain.model.WallpaperEntry
import java.io.File

/**
 * Thunder Styles is the only app that sets the system wallpaper (and runs "Auto light / dark"). This app asks it through
 * `content://com.thunder.styles.wallpaper`, so two apps never apply against each other. Here the wallpapers are only read.
 *
 * A ROM design goes by its id (Styles picks the light or dark picture itself and keeps following the theme); a photo or a
 * screen's own wallpaper goes as a file descriptor of the picture.
 */
object StylesBridge {

    private const val AUTHORITY = "com.thunder.styles.wallpaper"
    private val uri: Uri = Uri.parse("content://$AUTHORITY")

    fun available(context: Context): Boolean =
        runCatching { context.packageManager.resolveContentProvider(AUTHORITY, 0) != null }.getOrDefault(false)

    data class State(val design: String?, val dark: Boolean, val id: Int)

    /** Blocking. What Styles says is on now: the ROM design (null when it is something else), which picture of it, and the wallpaper id. */
    fun state(context: Context): State? {
        if (!available(context)) return null
        return runCatching {
            val r = context.contentResolver.call(uri, "state", null, null) ?: return null
            State(r.getString("design"), r.getBoolean("dark"), r.getInt("id", -1))
        }.getOrNull()
    }

    /** Blocking (call from a worker thread). Returns the wallpaper id that is on afterwards (0 when unknown), or null when Styles did not do it. */
    fun apply(context: Context, entry: WallpaperEntry, dark: Boolean): Int? {
        if (!available(context)) return null
        return runCatching {
            val extras = Bundle().apply { putBoolean("dark", dark) }
            var pfd: ParcelFileDescriptor? = null
            try {
                if (entry.key.startsWith("rom:")) {
                    extras.putString("design", entry.key.removePrefix("rom:"))
                    extras.putBoolean("auto", entry.lightPath != null && entry.darkPath != null)
                } else {
                    val path = entry.path(dark) ?: return null
                    pfd = ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                    extras.putParcelable("file", pfd)
                }
                val result = context.contentResolver.call(uri, "apply", null, extras) ?: return null
                if (result.getBoolean("ok")) result.getInt("id", 0) else null
            } finally {
                pfd?.close()
            }
        }.getOrNull()
    }
}
