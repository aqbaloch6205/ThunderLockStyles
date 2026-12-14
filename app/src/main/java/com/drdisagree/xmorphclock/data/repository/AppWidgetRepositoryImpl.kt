package com.drdisagree.xmorphclock.data.repository

import android.content.IntentSender
import android.graphics.Bitmap
import android.os.Build
import com.drdisagree.xmorphclock.data.source.AppWidgetContract
import com.drdisagree.xmorphclock.data.source.AppWidgetPreviews
import com.drdisagree.xmorphclock.data.source.AppWidgetProviders
import com.drdisagree.xmorphclock.data.source.AppWidgetSetupSource
import com.drdisagree.xmorphclock.data.source.PrefKeys
import com.drdisagree.xmorphclock.data.source.RootShell
import com.drdisagree.xmorphclock.data.source.XposedServiceSource
import com.drdisagree.xmorphclock.domain.model.AppWidgetOption
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef
import com.drdisagree.xmorphclock.domain.repository.AppWidgetRepository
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
        if (XposedServiceSource.readString(PrefKeys.APP_WIDGET_KEYS) != joined) {
            XposedServiceSource.edit { it.putString(PrefKeys.APP_WIDGET_KEYS, joined) }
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
