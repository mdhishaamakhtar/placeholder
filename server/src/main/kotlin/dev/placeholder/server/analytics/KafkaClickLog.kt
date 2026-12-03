package dev.placeholder.server.analytics

import dev.placeholder.server.infra.Kafka
import io.micrometer.core.instrument.MeterRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.apache.kafka.common.KafkaException
import org.slf4j.LoggerFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Clicks carried through Kafka: [ClickProducer] on the request, [ClickConsumer] in the background. Kafka keeps
 * them while Postgres is down and splits them between however many servers are running.
 */
class KafkaClickLog(
    private val kafka: Kafka,
    store: ClickStore,
    registry: MeterRegistry,
) : ClickLog {
    private val log = LoggerFactory.getLogger(KafkaClickLog::class.java)
    private val producer = ClickProducer(kafka, TOPIC, registry)
    private val consumer = ClickConsumer(kafka, TOPIC, DEAD_LETTER_TOPIC, store, registry)
    private val ready = CompletableDeferred<Unit>()

    override fun record(click: Click) = producer.record(click)

    /** Gets the topics and the producer ready, and consumes. */
    override fun start(scope: CoroutineScope): Job =
        scope.launch {
            launch {
                ensureTopics()
                producer.awaitPartitions()
                ready.complete(Unit)
            }
            consumer.start(this)
        }

    /**
     * Waits for the producer to be able to send, so a server that has just started doesn't drop the first visits
     * it sees. False if Kafka didn't answer in time: clicks are counted from the moment it does.
     */
    override suspend fun awaitReady(timeout: Duration): Boolean = withTimeoutOrNull(timeout) { ready.await() } != null

    private suspend fun ensureTopics() {
        var backoff = MIN_BACKOFF
        while (true) {
            try {
                kafka.ensureTopic(TOPIC, PARTITIONS)
                kafka.ensureTopic(DEAD_LETTER_TOPIC, DEAD_LETTER_PARTITIONS)
                return
            } catch (e: KafkaException) {
                log.warn("Kafka unavailable, retrying in {}: {}", backoff, e.message)
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF)
            }
        }
    }

    /** Sends the clicks the producer still holds. */
    override fun close() = producer.close()

    private companion object {
        const val TOPIC = "clicks"

        /** Enough to spread across a dozen consumers; partitions can be added later, but not removed. */
        const val PARTITIONS = 12

        /** Clicks that couldn't be counted, kept for someone to look at. Should stay empty. */
        const val DEAD_LETTER_TOPIC = "clicks.dead"
        const val DEAD_LETTER_PARTITIONS = 1
        val MIN_BACKOFF = 1.seconds
        val MAX_BACKOFF = 30.seconds
    }
}
