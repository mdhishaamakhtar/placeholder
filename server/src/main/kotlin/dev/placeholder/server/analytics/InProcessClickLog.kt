package dev.placeholder.server.analytics

import io.micrometer.core.instrument.MeterRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Clicks carried without a broker: they wait in this server's memory, and one coroutine writes them to Postgres
 * a batch at a time. For a deployment that is one small server, where a Kafka broker would cost more than the
 * rest of it put together.
 *
 * A batch is whatever arrived while the one before it was being written, so an idle server counts a click at once
 * and a busy one batches by itself, with no timer to wait out. While Postgres is down the clicks wait here and the
 * batch is retried with backoff; if [capacity] clicks are already waiting, new ones are dropped and counted in
 * `clicks.dropped`. Stopping the server writes what is still waiting before it exits.
 *
 * What this gives up against [KafkaClickLog]: clicks that are waiting here die with the process if it is killed
 * outright, there is nothing to replay rollups from, and a click that can never be counted is only logged, because
 * there is no dead-letter topic to keep it on.
 */
class InProcessClickLog(
    store: ClickStore,
    registry: MeterRegistry,
    private val capacity: Int = CAPACITY,
) : ClickLog {
    private val log = LoggerFactory.getLogger(InProcessClickLog::class.java)
    private val ingest = ClickIngest(store, registry)
    private val waiting = Channel<Click>(capacity)
    private val depth = AtomicInteger()
    private val recorded = registry.counter("clicks.recorded")
    private val notAccepted = registry.counter("clicks.dropped", "reason", "not_accepted")
    private val undelivered = registry.counter("clicks.dropped", "reason", "undelivered")

    init {
        registry.gauge("clicks.waiting", depth)
    }

    override fun record(click: Click) {
        if (waiting.trySend(click).isSuccess) {
            depth.incrementAndGet()
            recorded.increment()
        } else {
            // Full, or the server is stopping.
            notAccepted.increment()
            log.debug("Click {} not accepted: {} already waiting", click.id, depth.get())
        }
    }

    override fun start(scope: CoroutineScope): Job =
        scope.launch {
            var batch = emptyList<Click>()
            try {
                while (true) {
                    batch = nextBatch(waiting.receive())
                    untilCounted(batch)
                    batch = emptyList()
                }
            } finally {
                withContext(NonCancellable) { flush(batch) }
            }
        }

    /** Nothing to wait for: the queue takes clicks from the moment it exists. */
    override suspend fun awaitReady(timeout: Duration): Boolean = true

    /** [first] and whatever else is already waiting, up to a batch. */
    private fun nextBatch(first: Click): List<Click> =
        buildList {
            add(first)
            while (size < BATCH_SIZE) add(waiting.tryReceive().getOrNull() ?: break)
            depth.addAndGet(-size)
        }

    /** Counts [batch], however long Postgres takes to come back. */
    private suspend fun untilCounted(batch: List<Click>) {
        var backoff = MIN_BACKOFF
        while (true) {
            val failure = deliver(batch) ?: return
            log.warn("Retrying a batch of {} clicks in {}: {}", batch.size, backoff, failure.message)
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF)
        }
    }

    /**
     * The server is stopping: takes no more clicks, and writes [interrupted] (the batch it was stopped in the middle
     * of, which is safe to write again) and everything still waiting. Each batch gets one try, since nobody is going
     * to wait for Postgres to come back: if one fails, it and the rest are dropped and counted.
     */
    private suspend fun flush(interrupted: List<Click>) {
        waiting.close()
        var batch = interrupted
        while (true) {
            if (batch.isEmpty()) batch = nextBatch(waiting.tryReceive().getOrNull() ?: return)
            val failure = deliver(batch)
            if (failure != null) {
                var lost = batch.size
                while (waiting.tryReceive().isSuccess) lost++
                depth.set(0)
                undelivered.increment(lost.toDouble())
                log.warn("Stopped with {} clicks that couldn't be counted: {}", lost, failure.message)
                return
            }
            batch = emptyList()
        }
    }

    private suspend fun deliver(batch: List<Click>): Exception? =
        ingest.deliver(batch, click = { it }) { _, _ ->
            // Nowhere to keep it: the reason is in the log, and the click is counted as dropped.
        }

    /** Nothing to release: what was waiting was written when the background work stopped. */
    override fun close() = Unit

    private companion object {
        /** About 10 MB of clicks at most: a few seconds of a very busy server, or a long Postgres outage on a quiet one. */
        const val CAPACITY = 50_000
        const val BATCH_SIZE = 1_000
        val MIN_BACKOFF = 1.seconds
        val MAX_BACKOFF = 30.seconds
    }
}
