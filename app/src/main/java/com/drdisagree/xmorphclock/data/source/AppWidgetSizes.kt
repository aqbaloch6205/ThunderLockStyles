package com.drdisagree.xmorphclock.data.source

import android.appwidget.AppWidgetProviderInfo
import android.util.DisplayMetrics
import android.util.Size
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

internal object AppWidgetSizes {

    fun columns(info: AppWidgetProviderInfo, metrics: DisplayMetrics): Int =
        info.targetCellWidth.takeIf { it > 0 } ?: cells(info.minWidth / metrics.density)

    fun rows(info: AppWidgetProviderInfo, metrics: DisplayMetrics): Int =
        info.targetCellHeight.takeIf { it > 0 } ?: cells(info.minHeight / metrics.density)

    fun px(info: AppWidgetProviderInfo, metrics: DisplayMetrics): Size {
        val width = if (info.targetCellWidth > 0) info.targetCellWidth * CELL_WIDTH_DP * metrics.density else max(info.minWidth.toFloat(), MIN_DP * metrics.density)
        val height = if (info.targetCellHeight > 0) info.targetCellHeight * CELL_HEIGHT_DP * metrics.density else max(info.minHeight.toFloat(), MIN_DP * metrics.density)
        return Size(width.roundToInt(), height.roundToInt())
    }

    private fun cells(dp: Float): Int = ceil((dp + CELL_PADDING_DP) / CELL_STEP_DP).toInt().coerceAtLeast(1)

    private const val CELL_WIDTH_DP = 90f
    private const val CELL_HEIGHT_DP = 100f
    private const val MIN_DP = 40f
    private const val CELL_PADDING_DP = 30f
    private const val CELL_STEP_DP = 70f
}
