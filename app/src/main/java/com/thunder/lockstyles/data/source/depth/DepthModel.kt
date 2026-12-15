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
 * The two model files of the depth effect and their download, shown as one "Thunder Intelligence" download:
 *  - IS-Net (~170 MB): finds a subject (person, object)
 *  - Depth Anything V2 Small: tells near from far, for wallpapers without one clear subject (landscapes)
 *
 * Each file is looked up in this order:
 *  1. /system_ext/etc/thunder/depth/<name> (or /product/etc/...), for ROMs that ship it next to the app
 *  2. the app's no-backup files, downloaded on request
 *
 * The download runs in WorkManager (foreground, with a notification) and is built to survive anything:
 *  - it continues from the byte it stopped at, also after a pause, a lost connection, a reboot or a killed app
 *  - a partial file is only trusted when its size fits what was saved with it, and the server confirms the range
 *    (a changed file or a server that ignores ranges starts again from 0)
 *  - the finished file must have the right size and MD5 (when the file has one); a corrupt file is deleted and the download starts from 0
 *  - the files download one after the other; a file that is already on the device is skipped
 */
class DepthModel(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val directory = File(context.noBackupFilesDir, MODEL_DIR)
    private val stateFlow = MutableStateFlow(initial())

    val state: StateFlow<ModelDownload> = stateFlow.asStateFlow()

    enum class Outcome { DONE, RETRY, CORRUPT, FAILED }

    init {
        // A download that was running when the app died is still queued in WorkManager; make sure it is.
        if (stateFlow.value.phase == Phase.DOWNLOADING) enqueue(ExistingWorkPolicy.KEEP)
    }

    /** The subject model (IS-Net) to run, or null while it is not on the device. */
    fun file(): File? = fileOf(ISNET)

    /** The depth model (Depth Anything V2) to run, or null while it is not on the device. */
    fun depthFile(): File? = fileOf(DEPTH)

    private fun fileOf(spec: Spec): File? = spec.system.map(::File).firstOrNull { it.isFile && it.length() > 0 }
        ?: File(directory, spec.name).takeIf { it.isFile && it.length() > 0 }

    private fun allPresent() = SPECS.all { fileOf(it) != null }

    private fun partOf(spec: Spec) = File(directory, "${spec.name}.part")

    private fun nextMissing(): Spec? = SPECS.firstOrNull { fileOf(it) == null }

    private fun totalApprox() = SPECS.sumOf { it.approx }

    /** Bytes of the files that are complete, plus what is on the disk of the one in progress. */
    private fun overall(phase: Phase): ModelDownload {
        val done = SPECS.filter { fileOf(it) != null }.sumOf { it.approx }
        val current = nextMissing()?.let { partOf(it).takeIf(File::isFile)?.length() } ?: 0L
        return ModelDownload(phase, (done + current).coerceAtMost(totalApprox()), totalApprox())
    }

    /** Looks at the disk again, e.g. when the model was put into the ROM while the app was running. */
    fun refresh() {
        if (allPresent()) {
            if (stateFlow.value.phase != Phase.READY) stateFlow.value = ModelDownload(Phase.READY, 1L, 1L)
        } else if (stateFlow.value.phase == Phase.READY) {
            stateFlow.value = ModelDownload(Phase.IDLE)
            prefs.edit { putString(PHASE, Phase.IDLE.name) }
        }
    }

    /** Starts the download, or continues it from where it stopped. */
    fun start() {
        if (allPresent()) return refresh()
        if (stateFlow.value.active) return
        ModelNotifications.clearResult(context)
        prefs.edit { putString(PHASE, Phase.DOWNLOADING.name) }
        stateFlow.value = overall(Phase.DOWNLOADING)
        enqueue(ExistingWorkPolicy.REPLACE)
    }

    /** Stops the download; the part that is on the disk is kept and [start] continues from it. */
    fun pause() {
        if (!stateFlow.value.active) return
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        prefs.edit { putString(PHASE, Phase.PAUSED.name) }
        val paused = overall(Phase.PAUSED)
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
        if (allPresent()) return ModelDownload(Phase.READY, 1L, 1L)
        val phase = runCatching { Phase.valueOf(prefs.getString(PHASE, null) ?: Phase.IDLE.name) }.getOrDefault(Phase.IDLE)
        return when (phase) {
            Phase.DOWNLOADING, Phase.VERIFYING -> overall(Phase.DOWNLOADING)
            Phase.PAUSED, Phase.FAILED -> overall(phase)
            else -> overall(Phase.IDLE)
        }
    }

    private fun savedTotal(spec: Spec) = prefs.getLong(spec.name + TOTAL, 0L)

    // Called by the worker ------------------------------------------------------------------------------------------

    /** Takes a progress report of the worker. Returns false (and ignores it) when the user has paused in the meantime. */
    internal fun publish(download: ModelDownload): Boolean {
        if (prefs.getString(PHASE, null) == Phase.PAUSED.name) return false
        stateFlow.value = download
        return true
    }

    internal fun markFailed() {
        prefs.edit { putString(PHASE, Phase.FAILED.name) }
        val failed = overall(Phase.FAILED)
        stateFlow.value = failed
        ModelNotifications.failed(context, failed)
    }

    private fun markDone() {
        prefs.edit { putString(PHASE, Phase.READY.name) }
        stateFlow.value = ModelDownload(Phase.READY, 1L, 1L)
        ModelNotifications.clearResult(context)
    }

    /**
     * Downloads (or continues) the model. Reports progress through [onProgress].
     * Cancelling the caller leaves the partial file in place.
     */
    internal suspend fun download(onProgress: (ModelDownload) -> Unit): Outcome = withContext(Dispatchers.IO) {
        if (allPresent()) {
            markDone()
            return@withContext Outcome.DONE
        }
        directory.mkdirs()
        val total = totalApprox()
        var base = SPECS.filter { fileOf(it) != null }.sumOf { it.approx }
        for (spec in SPECS) {
            if (fileOf(spec) != null) continue
            val outcome = downloadOne(spec) { progress ->
                val shown = (base + progress.downloaded.coerceAtMost(spec.approx)).coerceAtMost(total)
                onProgress(ModelDownload(progress.phase, shown, total))
            }
            if (outcome != Outcome.DONE) return@withContext outcome
            base += spec.approx
        }
        markDone()
        Outcome.DONE
    }

    private suspend fun downloadOne(spec: Spec, onProgress: (ModelDownload) -> Unit): Outcome = withContext(Dispatchers.IO) {
        val target = File(directory, spec.name)
        val part = partOf(spec)
        val totalKey = spec.name + TOTAL
        val tagKey = spec.name + TAG
        var have = if (part.isFile) part.length() else 0L
        val knownTotal = savedTotal(spec)
        // A partial file with no saved size, or longer than the file it should become, cannot be trusted.
        if (have > 0 && (knownTotal <= 0 || have > knownTotal)) {
            part.delete()
            have = 0L
        }
        try {
            val connection = (URL(spec.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (have > 0) {
                    setRequestProperty("Range", "bytes=$have-")
                    prefs.getString(tagKey, null)?.let { setRequestProperty("If-Range", it) }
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
                    putLong(totalKey, total)
                    connection.getHeaderField("ETag")?.let { putString(tagKey, it) } ?: remove(tagKey)
                }
                onProgress(ModelDownload(Phase.DOWNLOADING, offset, total))
                if (transfer) copy(connection, part, offset, total, onProgress)
                if ((if (part.isFile) part.length() else 0L) != total) return@withContext Outcome.RETRY // connection ended early: continue next time
            } finally {
                connection.disconnect()
            }
            val finished = savedTotal(spec)
            onProgress(ModelDownload(Phase.VERIFYING, finished, finished))
            if (spec.md5 != null && md5(part) != spec.md5) {
                // corrupt: nothing of it can be trusted, the next run starts from 0
                part.delete()
                prefs.edit {
                    remove(totalKey)
                    remove(tagKey)
                }
                return@withContext Outcome.CORRUPT
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) return@withContext Outcome.FAILED
            prefs.edit {
                remove(totalKey)
                remove(tagKey)
            }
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

    private suspend fun copy(connection: HttpURLConnection, part: File, offset: Long, total: Long, onProgress: (ModelDownload) -> Unit) {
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
        private const val TOTAL = ".total"
        private const val TAG = ".etag"
        private const val MODEL_DIR = "depth"
        private const val TIMEOUT_MS = 30_000
        private const val BUFFER = 64 * 1024
        private const val SYNC_BYTES = 8L * 1024 * 1024
        private const val REPORT_MS = 400L
        private const val BACKOFF_SECONDS = 15L
        private const val RANGE_NOT_SATISFIABLE = 416
        private val RANGE = Regex("""bytes (\d+)-(\d+)/(\d+)""")

        /** One model file: where it comes from, how to check it, and about how big it is (for the one progress bar). */
        private class Spec(val name: String, val url: String, val md5: String?, val approx: Long) {
            val system = listOf("/system_ext/etc/thunder/depth/$name", "/product/etc/thunder/depth/$name")
        }

        private val ISNET = Spec(
            "isnet.onnx",
            "https://github.com/danielgatis/rembg/releases/download/v0.0.0/isnet-general-use.onnx",
            "fc16ebd8b0c10d971d3513d564d01e29",
            176_000_000L
        )

        // MD5 is null on purpose: it could not be checked when this was written. The download still checks that the whole
        // file arrived (the size the server reports). Put the real MD5 here once it is known.
        private val DEPTH = Spec(
            "depth_anything_v2_small.onnx",
            "https://huggingface.co/onnx-community/depth-anything-v2-small/resolve/main/onnx/model.onnx",
            null,
            99_000_000L
        )

        private val SPECS = listOf(ISNET, DEPTH)
    }
}
