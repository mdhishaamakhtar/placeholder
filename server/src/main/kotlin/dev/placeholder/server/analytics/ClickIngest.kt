package dev.placeholder.server.analytics

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import java.time.Duration

/**
 * Counts batches of clicks into [ClickStore] for whichever [ClickLog] delivered them, and decides what a failure
 * means: try the whole batch again later, or set the clicks that can never be counted aside so the rest move on.
 */
internal class ClickIngest(
    private val store: ClickStore,
    registry: MeterRegistry,
) {
    private val log = LoggerFactory.getLogger(ClickIngest::class.java)
    private val ingested = registry.counter("clicks.ingested")
    private val duplicates = registry.counter("clicks.duplicates")
    private val poison = registry.counter("clicks.dropped", "reason", "poison")
    private val batchTimer = Timer.builder("clicks.ingest").publishPercentiles(0.5, 0.99).register(registry)

    /**
     * Counts [batch], whose entries each carry the click that [click] reads from them. Returns null once every
     * entry is either counted or set aside, or the failure that means the whole batch should be tried again later.
     *
     * A batch that fails for a reason no retry will fix (a rollup row that can't be read, say) is taken one click
     * at a time: the clicks that fail on their own are handed to [setAside] with the reason and counted in
     * `clicks.dropped`, and the rest are counted. Without that, one bad click would stall every click behind it
     * for good. A transient failure, or [setAside] itself failing, is returned so the batch is retried.
     */
    suspend fun <T> deliver(
        batch: List<T>,
        click: (T) -> Click,
        setAside: suspend (entry: T, reason: String) -> Unit,
    ): Exception? {
        val failure = attempt { count(batch.map(click)) } ?: return null
        if (failure.isTransient()) return failure
        log.warn("A batch can't be counted as it is, taking it one click at a time: {}", failure.toString())
        return attempt {
            for (entry in batch) {
                val alone = attempt { count(listOf(click(entry))) } ?: continue
                if (alone.isTransient()) throw alone
                val reason = alone.toString()
                log.warn("Click {} for /{} can't be counted: {}", click(entry).id, click(entry).slug, reason)
                setAside(entry, reason)
                poison.increment()
            }
        }
    }

    private suspend fun count(clicks: List<Click>) {
        if (clicks.isEmpty()) return
        val started = System.nanoTime()
        val fresh = store.ingest(clicks)
        batchTimer.record(Duration.ofNanos(System.nanoTime() - started))
        ingested.increment(fresh.toDouble())
        duplicates.increment((clicks.size - fresh).toDouble())
    }

    /** Runs [block] and returns what it threw, if anything. Cancellation is never caught. */
    private inline fun attempt(block: () -> Unit): Exception? =
        try {
            block()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
}
