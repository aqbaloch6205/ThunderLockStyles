package com.drdisagree.xmorphclock.domain.model

data class AppWidgetOption(
    val provider: String,
    val packageName: String,
    val label: String,
    val appName: String,
    val columns: Int,
    val rows: Int,
    val aspect: Float,
    val size: Float,
    val configurable: Boolean
)
