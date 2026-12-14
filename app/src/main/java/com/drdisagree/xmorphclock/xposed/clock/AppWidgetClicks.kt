package com.drdisagree.xmorphclock.xposed.clock

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetHostView
import android.view.View
import android.widget.RemoteViews
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.hook.findField
import com.drdisagree.xmorphclock.xposed.hook.findMethod
import java.lang.reflect.Method
import java.lang.reflect.Proxy

@SuppressLint("PrivateApi")
internal object AppWidgetClicks {

    private val setter: Method? by lazy {
        AppWidgetHostView::class.java.findMethod(SET_HANDLER) { it.parameterCount == 1 }
    }

    private val handler: Any? by lazy {
        runCatching { create() }.onFailure { HookEnv.log("App widget clicks unavailable", it) }.getOrNull()
    }

    fun attach(view: AppWidgetHostView) {
        val value = handler ?: return
        runCatching { setter?.invoke(view, value) }
    }

    private fun create(): Any? {
        val type = Class.forName(HANDLER_CLASS)
        val fallback = RemoteViews::class.java.findField(DEFAULT_HANDLER)?.get(null) ?: return null
        val interaction = type.methods.firstOrNull { it.name == ON_INTERACTION } ?: return null
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
            when (method.name) {
                ON_INTERACTION -> {
                    val handled = runCatching { interaction.invoke(fallback, *args.orEmpty()) as? Boolean }.getOrNull() ?: false
                    val view = args?.getOrNull(0) as? View
                    val intent = args?.getOrNull(1) as? PendingIntent
                    if (handled && view != null && intent?.isActivity == true) KeyguardDismiss.request(view.context)
                    handled
                }
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.getOrNull(0)
                "toString" -> HANDLER_NAME
                else -> null
            }
        }
    }

    private const val HANDLER_CLASS = "android.widget.RemoteViews\$InteractionHandler"
    private const val HANDLER_NAME = "XMorphAppWidgetClicks"
    private const val DEFAULT_HANDLER = "DEFAULT_INTERACTION_HANDLER"
    private const val ON_INTERACTION = "onInteraction"
    private const val SET_HANDLER = "setInteractionHandler"
}
