package com.thunder.lockstyles.data.source

import android.content.Context
import android.graphics.Bitmap
import java.io.File

/**
 * Every saved screen keeps its own small picture of the wallpaper it was made on (screen_snaps/<id>.jpg). The card and
 * "use" read it when the wallpaper cannot be found by key any more (a system wallpaper set outside the app, a removed photo,
 * the ROM folder not readable), so a screen always shows and brings back its own wallpaper, like the OEM lock screen pages.
 */
class ScreenSnapshots(context: Context) {

    private val dir = File(context.filesDir, "screen_snaps").apply { mkdirs() }

    fun file(id: Long): File = File(dir, "$id.jpg")

    fun exists(id: Long): Boolean = file(id).isFile

    fun write(id: Long, bitmap: Bitmap): Boolean = runCatching {
        val target = file(id)
        val temp = File(dir, "$id.tmp")
        temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        temp.renameTo(target)
    }.getOrDefault(false)

    fun copy(from: Long, to: Long) {
        runCatching { if (exists(from)) file(from).copyTo(file(to), overwrite = true) }
    }

    fun delete(id: Long) {
        file(id).delete()
    }

    fun retainOnly(ids: Set<Long>) {
        dir.listFiles()?.forEach { f ->
            val id = f.nameWithoutExtension.toLongOrNull()
            if (id == null || id !in ids) f.delete()
        }
    }
}
