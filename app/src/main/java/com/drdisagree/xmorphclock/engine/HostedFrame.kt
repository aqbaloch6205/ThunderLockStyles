package com.drdisagree.xmorphclock.engine

import android.graphics.RectF
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef

data class HostedFrame(
    val layerId: String,
    val key: String,
    val appWidget: AppWidgetRef?,
    val rect: RectF,
    val alpha: Float
)
