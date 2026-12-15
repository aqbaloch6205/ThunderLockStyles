package com.thunder.lockstyles.core

import android.os.Process
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * One place that decides which thread work runs on, so a tap never waits behind a prefetch.
 *
 *  - [interactive]: something the person is waiting for right now (applying a screen, opening a card). Normal priority.
 *  - [compute]: heavy but needed soon (composing a clock, parsing faces, decoding a picture for the screen). Two to four threads.
 *  - [background]: prefetch and housekeeping (warming thumbnails, writing snapshots). Lowest priority and only two threads,
 *    so it never takes the cores the UI and the system wallpaper set need.
 *
 * Work that has parts runs them together with [both] / [forEachLimited] and joins at the end ("split and sync").
 */
object Work {

    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)

    val interactive: CoroutineDispatcher = pool("interactive", (cores / 2).coerceIn(2, 3), Process.THREAD_PRIORITY_DEFAULT)
    val compute: CoroutineDispatcher = pool("compute", (cores - 1).coerceIn(2, 4), Process.THREAD_PRIORITY_DEFAULT + Process.THREAD_PRIORITY_LESS_FAVORABLE)
    val background: CoroutineDispatcher = pool("background", 2, Process.THREAD_PRIORITY_BACKGROUND)

    /** Runs two jobs at the same time and waits for both. */
    suspend fun <A, B> both(
        dispatcher: CoroutineDispatcher = compute,
        first: suspend () -> A,
        second: suspend () -> B
    ): Pair<A, B> = coroutineScope {
        val a = async(dispatcher) { first() }
        val b = async(dispatcher) { second() }
        a.await() to b.await()
    }

    /** Runs [block] for every item with at most [limit] running at once (a burst of decodes does not flood the cores). */
    suspend fun <T> forEachLimited(
        items: Collection<T>,
        limit: Int = 2,
        dispatcher: CoroutineDispatcher = background,
        block: suspend (T) -> Unit
    ) = coroutineScope {
        val gate = Semaphore(limit.coerceAtLeast(1))
        items.map { item -> async(dispatcher) { gate.withPermit { block(item) } } }.forEach { it.await() }
    }

    private fun pool(name: String, threads: Int, priority: Int): CoroutineDispatcher {
        val counter = AtomicInteger()
        val factory = ThreadFactory { runnable ->
            Thread({
                runCatching { Process.setThreadPriority(priority) }
                runnable.run()
            }, "thunder-$name-${counter.incrementAndGet()}").apply { isDaemon = true }
        }
        return Executors.newFixedThreadPool(threads, factory).asCoroutineDispatcher()
    }
}
