package com.drdisagree.xmorphclock.xposed.signal

import com.drdisagree.xmorphclock.domain.model.HookReport
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.hook.findField
import com.drdisagree.xmorphclock.xposed.hook.findMethod
import com.drdisagree.xmorphclock.xposed.hook.hookAfter
import com.drdisagree.xmorphclock.xposed.report.HookReporter
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlin.math.max

class KeyguardTransitionSource : SignalSource {

    override val name = "KeyguardTransitionRepository"
    override val type = SignalType.KEYGUARD_PROGRESS

    private val method: Method? by lazy {
        HookEnv.findClass(REPOSITORY_CLASS)?.findMethod(EMIT_TRANSITION) { method ->
            method.parameterTypes.firstOrNull()?.name == STEP_CLASS
        }
    }

    private val stepClass: Class<*>? by lazy { HookEnv.findClass(STEP_CLASS) }
    private val fromField: Field? by lazy { stepClass?.findField("from") }
    private val toField: Field? by lazy { stepClass?.findField("to") }
    private val valueField: Field? by lazy { stepClass?.findField("value") }
    private val stateField: Field? by lazy { stepClass?.findField("transitionState") }

    override fun isSupported(): Boolean =
        method != null && fromField != null && toField != null && valueField != null

    override fun install() {
        method?.hookAfter { chain, _ ->
            val step = chain.args.firstOrNull() ?: return@hookAfter
            val from = (fromField?.get(step) as? Enum<*>)?.name ?: return@hookAfter
            val to = (toField?.get(step) as? Enum<*>)?.name ?: return@hookAfter
            val value = (valueField?.get(step) as? Float ?: return@hookAfter).coerceIn(0f, 1f)
            val doze = progressOf(from, to, value) { it in DOZE_STATES }
            ClockSignals.updateProgress(aod = doze, sleep = doze, asleep = to in DOZE_STATES, ambient = from == AOD || to == AOD)
            if (to in GONE_STATES) {
                val state = stateField?.get(step)?.let { (it as? Enum<*>)?.name ?: it.javaClass.simpleName }
                ClockSignals.updateUnlock(
                    when (state) {
                        CANCELED -> 0f
                        STARTED -> max(value, UNLOCK_STARTED)
                        else -> value
                    }
                )
            } else if (from in GONE_STATES) {
                ClockSignals.updateUnlock(1f - value)
            }
            if (to == LOCKSCREEN && value >= 1f) HookReporter.count(HookReport.LOCKSCREEN_SHOWN)
        }
    }

    private inline fun progressOf(from: String, to: String, value: Float, matches: (String) -> Boolean): Float {
        val fromMatch = matches(from)
        val toMatch = matches(to)
        return when {
            toMatch && !fromMatch -> value
            fromMatch && !toMatch -> 1f - value
            toMatch -> 1f
            else -> 0f
        }
    }
}

private const val REPOSITORY_CLASS =
    "com.android.systemui.keyguard.data.repository.KeyguardTransitionRepositoryImpl"
private const val STEP_CLASS = "com.android.systemui.keyguard.shared.model.TransitionStep"
private const val EMIT_TRANSITION = "emitTransition"
private const val AOD = "AOD"
private val DOZE_STATES = setOf(AOD, "DOZING")
private const val LOCKSCREEN = "LOCKSCREEN"
private val GONE_STATES = setOf("GONE", "UNDEFINED")
private const val STARTED = "STARTED"
private const val CANCELED = "CANCELED"
private const val UNLOCK_STARTED = 0.001f
