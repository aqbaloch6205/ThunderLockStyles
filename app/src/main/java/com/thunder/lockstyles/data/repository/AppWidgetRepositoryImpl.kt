package com.thunder.lockstyles.data.repository

import android.content.IntentSender
import android.graphics.Bitmap
import android.os.Build
import com.thunder.lockstyles.data.source.AppWidgetContract
import com.thunder.lockstyles.data.source.AppWidgetPreviews
import com.thunder.lockstyles.data.source.AppWidgetProviders
import com.thunder.lockstyles.data.source.AppWidgetSetupSource
import com.thunder.lockstyles.data.source.PrefKeys
import com.thunder.lockstyles.data.source.RootShell
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.domain.model.AppWidgetOption
import com.thunder.lockstyles.domain.model.AppWidgetRef
import com.thunder.lockstyles.domain.repository.AppWidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppWidgetRepositoryImpl(
    private val providers: AppWidgetProviders,
    private val previews: AppWidgetPreviews,
    private val setupSource: AppWidgetSetupSource
) : AppWidgetRepository {

    @Volatile
    private var bindGranted = false

    override suspend fun options(): List<AppWidgetOption> = withContext(Dispatchers.IO) { providers.options() }

    override suspend fun preview(provider: String): Bitmap? = previews.preview(provider)

    override suspend fun setup(ref: AppWidgetRef): IntentSender? {
        grantBind()
        return setupSource.request(ref)
    }

    override suspend fun sync(keys: Set<String>, inUse: Boolean) = withContext(Dispatchers.IO) {
        val joined = keys.sorted().joinToString(KEY_SEPARATOR)
        if (RemoteLinkSource.readString(PrefKeys.APP_WIDGET_KEYS) != joined) {
            RemoteLinkSource.edit { it.putString(PrefKeys.APP_WIDGET_KEYS, joined) }
        }
        if (inUse) grantBind()
    }

    private suspend fun grantBind() {
        if (bindGranted || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
        bindGranted = RootShell.run(AppWidgetContract.GRANT_COMMAND)
    }

    private companion object {
        const val KEY_SEPARATOR = ","
    }
}
