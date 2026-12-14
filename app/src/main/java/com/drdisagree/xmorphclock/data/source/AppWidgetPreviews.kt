package com.drdisagree.xmorphclock.data.source

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.util.Size
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef
import com.drdisagree.xmorphclock.engine.AppWidgetSnapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class AppWidgetPreviews(private val context: Context, private val providers: AppWidgetProviders) {

    private val dir = File(context.cacheDir, DIR)
    private val memory = object : LruCache<String, Bitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val renderLock = Mutex()
    private val writer = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val pending = HashMap<String, String>()
    private val renders = HashMap<String, Runnable>()
    private val failed = HashSet<String>()

    fun sized(slot: String, provider: String, widthDp: Int, heightDp: Int): Bitmap? {
        val key = "$provider$SIZE_SEPARATOR${widthDp}x$heightDp"
        memory[key]?.let { return it }
        if (key in failed || pending[slot] == key) return null
        val info = providers.info(provider) ?: return null
        if (info.previewLayout == 0) return null
        pending[slot] = key
        renders.remove(slot)?.let(main::removeCallbacks)
        val render = Runnable { render(slot, info, key, Size(widthDp, heightDp)) }
        renders[slot] = render
        main.postDelayed(render, SIZED_DELAY_MS)
        return null
    }

    private fun render(slot: String, info: AppWidgetProviderInfo, key: String, size: Size) {
        renders.remove(slot)
        if (pending.remove(slot) != key) return
        if (memory[key] == null) {
            val density = context.resources.displayMetrics.density
            val bitmap = layout(info, Size((size.width * density).roundToInt().coerceAtLeast(1), (size.height * density).roundToInt().coerceAtLeast(1)))
            if (bitmap == null) {
                failed += key
                return
            }
            memory.put(key, bitmap)
        }
        AppWidgetSnapshots.notifyChanged()
    }

    fun load(id: String): Bitmap? {
        if (!id.startsWith(AppWidgetRef.PREVIEW_PREFIX)) return null
        val provider = id.removePrefix(AppWidgetRef.PREVIEW_PREFIX)
        memory[provider]?.let { return it }
        val info = providers.info(provider) ?: return null
        cached(info)?.let { return remember(provider, it) }
        val layout = if (Looper.myLooper() == Looper.getMainLooper()) layout(info) else null
        val bitmap = layout ?: image(info) ?: return null
        save(info, bitmap)
        return remember(provider, bitmap)
    }

    suspend fun preview(provider: String): Bitmap? {
        memory[provider]?.let { return it }
        val info = withContext(Dispatchers.IO) { providers.info(provider) } ?: return null
        withContext(Dispatchers.IO) { cached(info) }?.let { return remember(provider, it) }
        val layout = if (info.previewLayout != 0) {
            renderLock.withLock {
                memory[provider] ?: withContext(Dispatchers.Main) { layout(info) }.also { delay(RENDER_GAP_MS) }
            }
        } else {
            null
        }
        val bitmap = layout ?: withContext(Dispatchers.IO) { image(info) } ?: return null
        save(info, bitmap)
        return remember(provider, bitmap)
    }

    private fun remember(provider: String, bitmap: Bitmap): Bitmap {
        memory.put(provider, bitmap)
        return bitmap
    }

    private fun cached(info: AppWidgetProviderInfo): Bitmap? {
        val file = File(dir, fileName(info))
        return if (file.isFile) BitmapFactory.decodeFile(file.path) else null
    }

    private fun save(info: AppWidgetProviderInfo, bitmap: Bitmap) {
        writer.execute {
            runCatching {
                dir.mkdirs()
                File(dir, fileName(info)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, QUALITY, it) }
            }
        }
    }

    private fun layout(info: AppWidgetProviderInfo, size: Size = AppWidgetSizes.px(info, context.resources.displayMetrics)): Bitmap? {
        if (info.previewLayout == 0) return null
        return runCatching {
            val themed = ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_DayNight)
            val view = RemoteViews(info.provider.packageName, info.previewLayout).apply(themed, FrameLayout(themed))
            view.measure(View.MeasureSpec.makeMeasureSpec(size.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(size.height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, size.width, size.height)
            val scale = min(1f, MAX_SIDE / max(size.width, size.height).toFloat())
            val bitmap = createBitmap((size.width * scale).roundToInt().coerceAtLeast(1), (size.height * scale).roundToInt().coerceAtLeast(1))
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            view.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun image(info: AppWidgetProviderInfo): Bitmap? {
        val drawable = runCatching { info.loadPreviewImage(context, 0) }.getOrNull()
            ?: runCatching { info.loadIcon(context, 0) }.getOrNull()
            ?: return null
        val size = AppWidgetSizes.px(info, context.resources.displayMetrics)
        return runCatching { drawable(drawable, size.width, size.height) }.getOrNull()
    }

    private fun drawable(drawable: Drawable, width: Int, height: Int): Bitmap {
        val intrinsicWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: width
        val intrinsicHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: height
        val scale = min(1f, MAX_SIDE / max(width, height).toFloat())
        val outWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val outHeight = (height * scale).roundToInt().coerceAtLeast(1)
        val fit = min(outWidth / intrinsicWidth.toFloat(), outHeight / intrinsicHeight.toFloat())
        val drawWidth = (intrinsicWidth * fit).roundToInt()
        val drawHeight = (intrinsicHeight * fit).roundToInt()
        val left = (outWidth - drawWidth) / 2
        val top = (outHeight - drawHeight) / 2
        val bitmap = createBitmap(outWidth, outHeight)
        drawable.setBounds(left, top, left + drawWidth, top + drawHeight)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private fun fileName(info: AppWidgetProviderInfo): String {
        val updated = runCatching { context.packageManager.getPackageInfo(info.provider.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        val digest = MessageDigest.getInstance(HASH).digest("${info.provider.flattenToString()}@$updated".toByteArray(Charsets.UTF_8))
        return digest.take(HASH_BYTES).joinToString("") { "%02x".format(it) } + EXTENSION
    }

    private companion object {
        const val DIR = "app_widget_previews"
        const val HASH = "SHA-256"
        const val HASH_BYTES = 8
        const val EXTENSION = ".png"
        const val QUALITY = 100
        const val MAX_SIDE = 480f
        const val MEMORY_BYTES = 24 * 1024 * 1024
        const val RENDER_GAP_MS = 24L
        const val SIZED_DELAY_MS = 90L
        const val SIZE_SEPARATOR = "@"
    }
}
