package dev.placeholder.server.analytics

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlin.time.Duration

/**
 * What carries a click from the request that saw it to [ClickStore]. There are two: [KafkaClickLog], which holds
 * clicks durably outside the servers, and [InProcessClickLog], for a deployment that would rather not run a broker.
 * Either way a click is counted exactly once, because [ClickStore] recognises one it has already counted.
 */
interface ClickLog : AutoCloseable {
    /** Takes [click] and returns at once. A log that can't take it drops it and counts it in `clicks.dropped`. */
    fun record(click: Click)

    /** Starts the background work, which stops when [scope] does. The job completes once it has all wound down. */
    fun start(scope: CoroutineScope): Job

    /** Waits up to [timeout] for [record] to be able to take clicks. False if it still can't. */
    suspend fun awaitReady(timeout: Duration): Boolean
}
