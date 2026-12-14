package com.drdisagree.xmorphclock.data.source

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Process
import com.drdisagree.xmorphclock.domain.model.AppWidgetOption
import kotlin.math.min

class AppWidgetProviders(private val context: Context) {

    @Volatile
    private var cache: Map<String, AppWidgetProviderInfo> = emptyMap()

    private val manager: AppWidgetManager
        get() = AppWidgetManager.getInstance(context)

    fun options(): List<AppWidgetOption> {
        val metrics = context.resources.displayMetrics
        val screen = min(metrics.widthPixels, metrics.heightPixels).toFloat().coerceAtLeast(1f)
        return installed()
            .filter { it.provider.packageName != context.packageName }
            .mapNotNull { info -> runCatching { option(info, screen) }.getOrNull() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, AppWidgetOption::appName).thenBy(String.CASE_INSENSITIVE_ORDER, AppWidgetOption::label))
    }

    fun info(provider: String): AppWidgetProviderInfo? {
        cache[provider]?.let { return it }
        if (ComponentName.unflattenFromString(provider) == null) return null
        installed()
        return cache[provider]
    }

    private fun installed(): List<AppWidgetProviderInfo> {
        val list = runCatching { manager.getInstalledProvidersForProfile(Process.myUserHandle()) }.getOrNull().orEmpty()
        cache = list.associateBy { it.provider.flattenToString() }
        return list
    }

    private fun option(info: AppWidgetProviderInfo, screen: Float): AppWidgetOption {
        val metrics = context.resources.displayMetrics
        val pm = context.packageManager
        val size = AppWidgetSizes.px(info, metrics)
        val packageName = info.provider.packageName
        val appName = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrDefault(packageName)
        return AppWidgetOption(
            provider = info.provider.flattenToString(),
            packageName = packageName,
            label = info.loadLabel(pm).orEmpty().ifBlank { appName },
            appName = appName,
            columns = AppWidgetSizes.columns(info, metrics),
            rows = AppWidgetSizes.rows(info, metrics),
            aspect = size.width.toFloat() / size.height.coerceAtLeast(1),
            size = (size.width / screen).coerceIn(MIN_SIZE, MAX_SIZE),
            configurable = info.configure != null && (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0
        )
    }

    private companion object {
        const val MIN_SIZE = 0.3f
        const val MAX_SIZE = 0.92f
    }
}
