package com.thunder.lockstyles.data.source.depth

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.domain.model.ModelDownload.Phase
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The IS-Net model file (~170 MB) and its download.
 *
 * The file is looked up in this order:
 *  1. /system_ext/etc/thunder/depth/isnet.onnx (or /product/etc/...), for ROMs that ship it next to the app
 *  2. the app's no-backup files, downloaded on request
 *
 * The download runs in WorkManager (foreground, with a notification) and is built to survive anything:
 *  - it continues from the byte it stopped at, also after a pause, a lost connection, a reboot or a killed app
 *  - a partial file is only trusted when its size fits what was saved with it, and the server confirms the range
 *    (a changed file or a server that ignores ranges starts again from 0)
 *  - the finished file must have the right size and MD5; a corrupt file is deleted and the download starts from 0
 */
class DepthModel(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val directory = File(context.noBackupFilesDir, MODEL_DIR)
    private val target = File(directory, MODEL_NAME)
    private val part = File(directory, "$MODEL_NAME.part")
    private val stateFlow = MutableStateFlow(initial())

    val state: StateFlow<ModelDownload> = stateFlow.asStateFlow()

    enum class Outcome { DONE, RETRY, CORRUPT, FAILED }

    init {
        // A download that was running when the app died is still queued in WorkManager; make sure it is.
        if (stateFlow.value.phase == Phase.DOWNLOADING) enqueue(ExistingWorkPolicy.KEEP)
    }

    /** The model file to run, or null while it is not on the device. */
    fun file(): File? = SYSTEM_MODELS.map(::File).firstOrNull { it.isFile && it.length() > 0 }
        ?: target.takeIf { it.isFile && it.length() > 0 }

    /** Looks at the disk again, e.g. when the model was put into the ROM while the app was running. */
    fun refresh() {
        if (file() != null) {
            if (stateFlow.value.phase != Phase.READY) stateFlow.value = ModelDownload(Phase.READY, 1L, 1L)
        } else if (stateFlow.value.phase == Phase.READY) {
            stateFlow.value = ModelDownload(Phase.IDLE)
            prefs.edit { putString(PHASE, Phase.IDLE.name) }
        }
    }

    /** Starts the download, or continues it from where it stopped. */
    fun start() {
        if (file() != null) return refresh()
        if (stateFlow.value.active) return
        ModelNotifications.clearResult(context)
        prefs.edit { putString(PHASE, Phase.DOWNLOADING.name) }
        stateFlow.value = ModelDownload(Phase.DOWNLOADING, partLength(), savedTotal())
        enqueue(ExistingWorkPolicy.REPLACE)
    }

    /** Stops the download; the part that is on the disk is kept and [start] continues from it. */
    fun pause() {
        if (!stateFlow.value.active) return
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        prefs.edit { putString(PHASE, Phase.PAUSED.name) }
        val paused = ModelDownload(Phase.PAUSED, partLength(), savedTotal())
        stateFlow.value = paused
        ModelNotifications.paused(context, paused)
    }

    private fun enqueue(policy: ExistingWorkPolicy) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
        }
    }

    private fun initial(): ModelDownload {
        if (file() != null) return ModelDownload(Phase.READY, 1L, 1L)
        val phase = runCatching { Phase.valueOf(prefs.getString(PHASE, null) ?: Phase.IDLE.name) }.getOrDefault(Phase.IDLE)
        return when (phase) {
            Phase.DOWNLOADING, Phase.VERIFYING -> ModelDownload(Phase.DOWNLOADING, partLength(), savedTotal())
            Phase.PAUSED, Phase.FAILED -> ModelDownload(phase, partLength(), savedTotal())
            else -> ModelDownload(Phase.IDLE, partLength(), savedTotal())
        }
    }

    private fun partLength() = if (part.isFile) part.length() else 0L

    private fun savedTotal() = prefs.getLong(TOTAL, 0L)

    // Called by the worker ------------------------------------------------------------------------------------------

    /** Takes a progress report of the worker. Returns false (and ignores it) when the user has paused in the meantime. */
    internal fun publish(download: ModelDownload): Boolean {
        if (prefs.getString(PHASE, null) == Phase.PAUSED.name) return false
        stateFlow.value = download
        return true
    }

    internal fun markFailed() {
        prefs.edit { putString(PHASE, Phase.FAILED.name) }
        val failed = ModelDownload(Phase.FAILED, partLength(), savedTotal())
        stateFlow.value = failed
        ModelNotifications.failed(context, failed)
    }

    private fun markDone() {
        prefs.edit {
            putString(PHASE, Phase.READY.name)
            remove(TOTAL)
            remove(TAG)
        }
        stateFlow.value = ModelDownload(Phase.READY, 1L, 1L)
        ModelNotifications.clearResult(context)
    }

    /**
     * Downloads (or continues) the model. Reports progress through [onProgress].
     * Cancelling the caller leaves the partial file in place.
     */
    internal suspend fun download(onProgress: (ModelDownload) -> Unit): Outcome = withContext(Dispatchers.IO) {
        if (file() != null) {
            markDone()
            return@withContext Outcome.DONE
        }
        directory.mkdirs()
        var have = partLength()
        val knownTotal = savedTotal()
        // A partial file with no saved size, or longer than the file it should become, cannot be trusted.
        if (have > 0 && (knownTotal <= 0 || have > knownTotal)) {
            part.delete()
            have = 0L
        }
        try {
            val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (have > 0) {
                    setRequestProperty("Range", "bytes=$have-")
                    prefs.getString(TAG, null)?.let { setRequestProperty("If-Range", it) }
                }
            }
            try {
                val code = connection.responseCode
                var offset = have
                var total = knownTotal
                var transfer = true
                when (code) {
                    HttpURLConnection.HTTP_PARTIAL -> {
                        val range = parseRange(connection.getHeaderField("Content-Range"))
                        if (range == null || range.first != have) {
                            // the server did not give the bytes asked for: throw the part away and start from 0
                            part.delete()
                            return@withContext Outcome.RETRY
                        }
                        total = range.second
                    }
                    HttpURLConnection.HTTP_OK -> {
                        // no range support, or the file on the server changed: from the beginning
                        offset = 0L
                        total = connection.contentLengthLong
                    }
                    RANGE_NOT_SATISFIABLE -> {
                        if (have > 0 && have == knownTotal) transfer = false else {
                            part.delete()
                            return@withContext Outcome.RETRY
                        }
                    }
                    else -> return@withContext Outcome.RETRY
                }
                if (total <= 0) {
                    part.delete()
                    return@withContext Outcome.RETRY
                }
                prefs.edit {
                    putLong(TOTAL, total)
                    connection.getHeaderField("ETag")?.let { putString(TAG, it) } ?: remove(TAG)
                }
                onProgress(ModelDownload(Phase.DOWNLOADING, offset, total))
                if (transfer) copy(connection, offset, total, onProgress)
                if (partLength() != total) return@withContext Outcome.RETRY // connection ended early: continue next time
            } finally {
                connection.disconnect()
            }
            onProgress(ModelDownload(Phase.VERIFYING, savedTotal(), savedTotal()))
            if (md5(part) != MODEL_MD5) {
                // corrupt: nothing of it can be trusted, the next run starts from 0
                part.delete()
                prefs.edit {
                    remove(TOTAL)
                    remove(TAG)
                }
                return@withContext Outcome.CORRUPT
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) return@withContext Outcome.FAILED
            markDone()
            Outcome.DONE
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (!isActive) throw CancellationException("download stopped")
            Outcome.RETRY // network or disk trouble: the part on the disk stays so the next try continues from it
        } catch (e: SecurityException) {
            Outcome.FAILED
        }
    }

    private suspend fun copy(connection: HttpURLConnection, offset: Long, total: Long, onProgress: (ModelDownload) -> Unit) {
        coroutineScope {
            // Cancelling (Pause) has to unblock a read that is waiting for the network.
            val watcher = launch {
                try {
                    awaitCancellation()
                } finally {
                    connection.disconnect()
                }
            }
            try {
                connection.inputStream.use { input ->
                    FileOutputStream(part, offset > 0).use { output ->
                        val buffer = ByteArray(BUFFER)
                        var done = offset
                        var synced = 0L
                        var reported = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            synced += read
                            if (synced >= SYNC_BYTES) {
                                output.fd.sync()
                                synced = 0L
                            }
                            val now = SystemClock.elapsedRealtime()
                            if (now - reported >= REPORT_MS) {
                                reported = now
                                onProgress(ModelDownload(Phase.DOWNLOADING, done, total))
                            }
                        }
                        output.fd.sync()
                    }
                }
            } finally {
                watcher.cancel()
            }
        }
    }

    /** "bytes 100-999/1000" -> (100, 1000) */
    private fun parseRange(header: String?): Pair<Long, Long>? {
        val match = header?.let { RANGE.matchEntire(it.trim()) } ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: return null
        return start to total
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val WORK = "depth_model_download"
        const val MAX_ATTEMPTS = 6
        private const val PREFS = "depth_model"
        private const val PHASE = "phase"
        private const val TOTAL = "total"
        private const val TAG = "etag"
        private const val MODEL_DIR = "depth"
        private const val MODEL_NAME = "isnet.onnx"
        private const val MODEL_URL = "https://github.com/danielgatis/rembg/releases/download/v0.0.0/isnet-general-use.onnx"
        private const val MODEL_MD5 = "fc16ebd8b0c10d971d3513d564d01e29"
        private const val TIMEOUT_MS = 30_000
        private const val BUFFER = 64 * 1024
        private const val SYNC_BYTES = 8L * 1024 * 1024
        private const val REPORT_MS = 400L
        private const val BACKOFF_SECONDS = 15L
        private const val RANGE_NOT_SATISFIABLE = 416
        private val RANGE = Regex("""bytes (\d+)-(\d+)/(\d+)""")
        private val SYSTEM_MODELS = listOf("/system_ext/etc/thunder/depth/isnet.onnx", "/product/etc/thunder/depth/isnet.onnx")
    }
}
