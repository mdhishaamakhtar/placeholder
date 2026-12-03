package dev.placeholder.server

import dev.placeholder.server.analytics.Click
import dev.placeholder.server.analytics.ClickConsumer
import dev.placeholder.server.analytics.ClickDays
import dev.placeholder.server.analytics.ClickProducer
import dev.placeholder.server.analytics.ClickStore
import dev.placeholder.server.analytics.InProcessClickLog
import dev.placeholder.server.infra.Database
import dev.placeholder.server.infra.Kafka
import dev.placeholder.server.infra.Redis
import dev.placeholder.shared.CreateSnipRequest
import dev.placeholder.shared.CreateSnipResponse
import dev.placeholder.shared.Credentials
import dev.placeholder.shared.LinkStats
import dev.placeholder.shared.SnipPage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.insert
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

class AnalyticsTest {
    private fun withApp(
        kafka: Kafka? = TestEnv.kafka(),
        block: suspend ApplicationTestBuilder.(newClient: suspend () -> HttpClient) -> Unit,
    ) = testApplication {
        val config = TestEnv.config()
        val components = AppComponents(config, Redis(config.redisUrl!!), kafka)
        environment { this.config = MapApplicationConfig() }
        application {
            configure(components)
            components.clicks.start(this)
            runBlocking { components.clicks.awaitReady(15.seconds) }
        }
        val newClient: suspend () -> HttpClient = {
            createClient {
                followRedirects = false
                install(ContentNegotiation) { json() }
                install(HttpCookies)
            }.also {
                it.post("/api/account/signup") {
                    contentType(ContentType.Application.Json)
                    setBody(Credentials("clicks-${Uuid.random()}@example.com", "correct horse battery"))
                }
            }
        }
        try {
            block(newClient)
        } finally {
            components.close()
        }
    }

    private suspend fun HttpClient.createLink(): String =
        post("/api/snips") {
            contentType(ContentType.Application.Json)
            setBody(CreateSnipRequest("https://example.com/${Uuid.random()}"))
        }.body<CreateSnipResponse>().slug

    private suspend fun HttpClient.visit(
        slug: String,
        userAgent: String,
    ) = get("/$slug") { header(HttpHeaders.UserAgent, userAgent) }

    /** Clicks land asynchronously: read until [check] holds, or fail with the last value seen. */
    private suspend fun <T> eventually(
        read: suspend () -> T,
        check: (T) -> Boolean,
    ): T {
        val deadline = TimeSource.Monotonic.markNow() + 15.seconds
        while (true) {
            val value = read()
            if (check(value)) return value
            if (deadline.hasPassedNow()) throw AssertionError("Condition not met in time; last value: $value")
            delay(100.milliseconds)
        }
    }

    @Test
    fun visitsFlowThroughKafkaAndAreCountedOnce() = visitsAreCountedOnce(TestEnv.kafka())

    @Test
    fun visitsAreCountedOnceWithoutKafka() = visitsAreCountedOnce(kafka = null)

    private fun visitsAreCountedOnce(kafka: Kafka?) =
        withApp(kafka) { newClient ->
            val owner = newClient()
            val slug = owner.createLink()
            val visitor = newClient()
            // HEADs only ask where the link goes, so they aren't visits. Sent first: clicks for one link are counted
            // in order, so if these were counted, the total below could never be exactly 5.
            repeat(3) {
                val head = visitor.head("/$slug") { header(HttpHeaders.UserAgent, BROWSER) }
                assertEquals(HttpStatusCode.Found, head.status)
            }
            repeat(3) { assertEquals(HttpStatusCode.Found, visitor.visit(slug, BROWSER).status) }
            repeat(2) { visitor.visit(slug, "Mozilla/5.0 (iPhone) Safari/26.0") }
            // Link previews aren't visits.
            visitor.visit(slug, "Slackbot-LinkExpanding 1.0 (+https://api.slack.com/robots)")

            val stats = eventually({ owner.get("/api/snips/$slug/stats").body<LinkStats>() }) { it.visits == 5L }
            assertEquals(2L, stats.visitors)
            assertEquals(30, stats.days.size)
            assertEquals(5L, stats.days.last().visits)
            assertEquals(LocalDate.now(ZoneOffset.UTC).toString(), stats.days.last().day)

            val listed =
                owner
                    .get("/api/me/snips")
                    .body<SnipPage>()
                    .items
                    .single { it.slug == slug }
            assertEquals(5L, listed.visits)
        }

    @Test
    fun redirectsWorkWhileKafkaIsUnreachable() =
        withApp(kafka = Kafka("localhost:1", replicationFactor = 1)) { newClient ->
            val slug = newClient().createLink()
            val visitor = newClient()
            repeat(20) { assertEquals(HttpStatusCode.Found, visitor.visit(slug, BROWSER).status) }
        }

    @Test
    fun statsAreOnlyForTheOwner() =
        withApp { newClient ->
            val slug = newClient().createLink()
            assertEquals(HttpStatusCode.NotFound, newClient().get("/api/snips/$slug/stats").status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/api/snips/$slug/stats").status)
        }

    @Test
    fun aRedeliveredBatchIsCountedOnce() =
        runBlocking {
            val config = TestEnv.config()
            Database(config).use { db ->
                val store = ClickStore(db)
                val slug = "r" + Uuid.random().toString().take(6)
                val now = System.currentTimeMillis()
                val batch = (1..50).map { Click(Uuid.random(), slug, now, "visitor-$it") }

                assertEquals(50, store.ingest(batch))
                // The same batch again (the consumer died between commit and acknowledgement), plus a repeat within it.
                assertEquals(0, store.ingest(batch + batch.first()))
                val today = LocalDate.now(ZoneOffset.UTC)
                assertEquals(50L, store.stats(slug, today).visits)
            }
        }

    @Test
    fun aBatchADeadConsumerNeverCommittedIsCountedByAnother() =
        runBlocking {
            val kafka = TestEnv.kafka()
            val topic = "clicks-${Uuid.random()}"
            kafka.ensureTopic(topic, partitions = 3)
            Database(TestEnv.config()).use { db ->
                val store = ClickStore(db)
                val slug = "a" + Uuid.random().toString().take(6)
                ClickProducer(kafka, topic, SimpleMeterRegistry()).use { producer ->
                    producer.awaitPartitions()
                    (1..3).forEach {
                        producer.record(Click(Uuid.random(), slug, System.currentTimeMillis(), "visitor-$it"))
                    }
                }

                // A consumer reads the clicks and dies before committing its offsets.
                kafka.consumer(ClickConsumer.GROUP, maxRecords = 100).use { dead ->
                    dead.subscribe(listOf(topic))
                    eventually({ dead.poll(Duration.ofMillis(200)).count() }) { it == 3 }
                }

                coroutineScope {
                    val survivor = ClickConsumer(kafka, topic, "$topic.dead", store, SimpleMeterRegistry()).start(this)
                    val today = LocalDate.now(ZoneOffset.UTC)
                    eventually({ store.stats(slug, today).visits }) { it == 3L }
                    survivor.cancelAndJoin()
                }
            }
        }

    @Test
    fun aPoisonedRollupRowIsDeadLetteredAndThePartitionMovesOn() =
        runBlocking {
            val kafka = TestEnv.kafka()
            val topic = "clicks-${Uuid.random()}"
            val deadLetters = "$topic.dead"
            // One partition, so the healthy link's clicks queue behind the poisoned link's and can only be
            // counted once the consumer has got past them.
            kafka.ensureTopic(topic, partitions = 1)
            kafka.ensureTopic(deadLetters, partitions = 1)
            Database(TestEnv.config()).use { db ->
                val store = ClickStore(db)
                val poisoned = "p" + Uuid.random().toString().take(6)
                val healthy = "h" + Uuid.random().toString().take(6)
                val today = LocalDate.now(ZoneOffset.UTC)
                // A rollup row whose sketch can't be read: every batch that touches it fails, and no retry helps.
                db.query {
                    ClickDays.insert {
                        it[slug] = poisoned
                        it[day] = today
                        it[visits] = 0
                        it[visitors] = byteArrayOf(1, 2, 3)
                    }
                }

                ClickProducer(kafka, topic, SimpleMeterRegistry()).use { producer ->
                    producer.awaitPartitions()
                    repeat(3) { producer.record(Click(Uuid.random(), poisoned, System.currentTimeMillis(), "v$it")) }
                    repeat(3) { producer.record(Click(Uuid.random(), healthy, System.currentTimeMillis(), "v$it")) }
                }

                val registry = SimpleMeterRegistry()
                coroutineScope {
                    val consumer = ClickConsumer(kafka, topic, deadLetters, store, registry).start(this)
                    eventually({ store.stats(healthy, today).visits }) { it == 3L }
                    consumer.cancelAndJoin()
                }
                assertEquals(3.0, registry.counter("clicks.dropped", "reason", "poison").count())

                kafka.consumer("dead-letter-reader-${Uuid.random()}", maxRecords = 100).use { reader ->
                    reader.subscribe(listOf(deadLetters))
                    val dead = mutableListOf<Click>()
                    eventually({
                        reader.poll(Duration.ofMillis(200)).forEach { dead += Click.fromJson(it.value())!! }
                        dead.size
                    }) {
                        it == 3
                    }
                    assertEquals(setOf(poisoned), dead.map { it.slug }.toSet())
                }
            }
        }

    @Test
    fun withoutKafkaAPoisonedRollupRowIsSkippedAndTheRestAreCounted() =
        runBlocking {
            Database(TestEnv.config()).use { db ->
                val store = ClickStore(db)
                val poisoned = "p" + Uuid.random().toString().take(6)
                val healthy = "h" + Uuid.random().toString().take(6)
                val today = LocalDate.now(ZoneOffset.UTC)
                db.query {
                    ClickDays.insert {
                        it[slug] = poisoned
                        it[day] = today
                        it[visits] = 0
                        it[visitors] = byteArrayOf(1, 2, 3)
                    }
                }

                val registry = SimpleMeterRegistry()
                val log = InProcessClickLog(store, registry)
                // Queued before anything reads them, so all six are one batch, the poisoned link's clicks first.
                repeat(3) { log.record(Click(Uuid.random(), poisoned, System.currentTimeMillis(), "v$it")) }
                repeat(3) { log.record(Click(Uuid.random(), healthy, System.currentTimeMillis(), "v$it")) }
                coroutineScope {
                    val job = log.start(this)
                    eventually({ store.stats(healthy, today).visits }) { it == 3L }
                    job.cancelAndJoin()
                }
                assertEquals(3.0, registry.counter("clicks.dropped", "reason", "poison").count())
                assertEquals(3.0, registry.counter("clicks.ingested").count())
            }
        }

    @Test
    fun withoutKafkaClicksStillWaitingWhenTheServerStopsAreCounted() =
        runBlocking {
            Database(TestEnv.config()).use { db ->
                val store = ClickStore(db)
                val slug = "w" + Uuid.random().toString().take(6)
                val today = LocalDate.now(ZoneOffset.UTC)
                val registry = SimpleMeterRegistry()
                val log = InProcessClickLog(store, registry)
                // Twenty batches' worth: the log is stopped as soon as the first has landed, with the rest waiting.
                repeat(20_000) { log.record(Click(Uuid.random(), slug, System.currentTimeMillis(), "v${it % 100}")) }
                coroutineScope {
                    val job = log.start(this)
                    eventually({ store.stats(slug, today).visits }) { it > 0L }
                    job.cancelAndJoin()
                }
                assertEquals(20_000L, store.stats(slug, today).visits)

                // Stopped: a click that arrives now has nobody to write it, so it's refused and counted.
                log.record(Click(Uuid.random(), slug, System.currentTimeMillis(), "late"))
                assertEquals(1.0, registry.counter("clicks.dropped", "reason", "not_accepted").count())
            }
        }

    @Test
    fun withoutKafkaAFullQueueDropsClicksInsteadOfGrowing() {
        val config = TestEnv.config()
        Database(config).use { db ->
            val registry = SimpleMeterRegistry()
            // Never started, so nothing drains it.
            val log = InProcessClickLog(ClickStore(db), registry, capacity = 2)
            repeat(5) { log.record(Click(Uuid.random(), "full", System.currentTimeMillis(), "v$it")) }
            assertEquals(2.0, registry.counter("clicks.recorded").count())
            assertEquals(3.0, registry.counter("clicks.dropped", "reason", "not_accepted").count())
            assertEquals(2.0, registry.get("clicks.waiting").gauge().value())
        }
    }

    @Test
    fun uniqueVisitorsAreEstimatedClosely() =
        runBlocking {
            Database(TestEnv.config()).use { db ->
                val store = ClickStore(db)
                val slug = "u" + Uuid.random().toString().take(6)
                val today = LocalDate.now(ZoneOffset.UTC)
                val dayMillis = 86_400_000L
                val now = System.currentTimeMillis()
                // 20,000 visits by 8,000 people over two days; 2,000 of them come back on the second day.
                val yesterday = (0 until 5_000).map { Click(Uuid.random(), slug, now - dayMillis, "v$it") }
                val todays = (3_000 until 8_000).flatMap { v -> List(3) { Click(Uuid.random(), slug, now, "v$v") } }
                (yesterday + todays).chunked(1_000).forEach { store.ingest(it) }

                val stats = store.stats(slug, today)
                assertEquals(20_000L, stats.visits)
                assertWithin(8_000, stats.visitors)
                assertWithin(5_000, stats.days.last().visitors)
                assertWithin(5_000, stats.days[stats.days.size - 2].visitors)
            }
        }

    private fun assertWithin(
        expected: Long,
        actual: Long,
        tolerance: Double = 0.03,
    ) = assertTrue(abs(actual - expected) <= expected * tolerance, "Expected about $expected, got $actual")

    private companion object {
        const val BROWSER = "Mozilla/5.0 (Macintosh) Firefox/140.0"
    }
}
