package com.thunder.lockstyles.core

import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * A cache that loads each key once. Two cards (or a card and a prefetch) asking for the same picture at the same moment
 * share one decode instead of decoding twice, and a request that gives up (the card scrolled away) does not stop the load:
 * the result still lands in the cache for the next request.
 *
 * [get] runs the load on [Work.interactive] (the caller is waiting), [warm] on [Work.background] (nobody is waiting).
 */
class SmartLoader<K : Any, V : Any>(
    maxBytes: Int,
    private val measure: (V) -> Int,
    private val load: suspend (K) -> V?
) {
    private val cache = object : LruCache<K, V>(maxBytes) {
        override fun sizeOf(key: K, value: V): Int = measure(value).coerceAtLeast(1)
    }
    private val running = ConcurrentHashMap<K, CompletableDeferred<V?>>()
    private val scope = CoroutineScope(SupervisorJob())

    fun peek(key: K): V? = cache.get(key)

    suspend fun get(key: K): V? = fetch(key, Work.interactive).await()

    /** Starts the load in the background and returns at once. */
    fun warm(key: K) {
        if (cache.get(key) == null) fetch(key, Work.background)
    }

    fun remove(match: (K) -> Boolean) {
        cache.snapshot().keys.filter(match).forEach { cache.remove(it) }
    }

    private fun fetch(key: K, dispatcher: CoroutineDispatcher): CompletableDeferred<V?> {
        cache.get(key)?.let { return CompletableDeferred(it) }
        val fresh = CompletableDeferred<V?>()
        val existing = running.putIfAbsent(key, fresh)
        if (existing != null) return existing
        scope.launch(dispatcher) {
            val value = try {
                load(key)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (value != null) cache.put(key, value)
            running.remove(key)
            fresh.complete(value)
        }
        return fresh
    }
}
