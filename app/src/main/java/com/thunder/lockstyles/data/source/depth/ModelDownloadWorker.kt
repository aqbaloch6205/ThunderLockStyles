package com.thunder.lockstyles.data.source.depth

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.thunder.lockstyles.ThunderLockStylesApp
import com.thunder.lockstyles.domain.model.ModelDownload

class ModelDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val model: DepthModel?
        get() = (applicationContext as? ThunderLockStylesApp)?.container?.depthModel

    override suspend fun getForegroundInfo(): ForegroundInfo =
        ModelNotifications.foreground(applicationContext, model?.state?.value ?: ModelDownload(ModelDownload.Phase.DOWNLOADING))

    override suspend fun doWork(): Result {
        val model = model ?: return Result.failure()
        // Starting a foreground service can be refused when the work runs in the background; the download goes on without it.
        runCatching { setForeground(getForegroundInfo()) }
        return when (model.download { progress ->
            if (model.publish(progress)) ModelNotifications.update(applicationContext, progress)
        }) {
            DepthModel.Outcome.DONE -> {
                ModelNotifications.done(applicationContext)
                Result.success()
            }
            DepthModel.Outcome.RETRY, DepthModel.Outcome.CORRUPT ->
                if (runAttemptCount + 1 >= DepthModel.MAX_ATTEMPTS) failed(model) else Result.retry()
            DepthModel.Outcome.FAILED -> failed(model)
        }
    }

    private fun failed(model: DepthModel): Result {
        model.markFailed()
        return Result.failure()
    }
}
