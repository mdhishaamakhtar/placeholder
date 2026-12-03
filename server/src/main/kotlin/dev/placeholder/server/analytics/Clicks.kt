package dev.placeholder.server.analytics

import dev.placeholder.shared.LinkStats
import dev.placeholder.shared.SnipPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.uuid.Uuid

/**
 * Visit counting, end to end. A visit is recorded on the request ([record]), carried by a [ClickLog] and rolled up
 * by day in Postgres ([ClickStore]), where the owner reads it.
 */
class Clicks(
    private val log: ClickLog,
    private val store: ClickStore,
    private val visitors: Visitors,
) : AutoCloseable {
    /** Counts a visit to [slug], unless it came from a bot. Returns at once; the count lands a moment later. */
    fun record(
        slug: String,
        ip: String,
        userAgent: String?,
        now: Long = System.currentTimeMillis(),
    ) {
        if (userAgent == null || Bots.isBot(userAgent)) return
        log.record(Click(Uuid.random(), slug, now, visitors.id(ip, userAgent)))
    }

    /** Starts the log's background work, which stops when [scope] does. The job completes once it has wound down. */
    fun start(scope: CoroutineScope): Job = log.start(scope)

    /**
     * Waits up to [timeout] for the log to be able to take clicks, so a server that has just started doesn't drop
     * the first visits it sees. False if it still can't: the server starts anyway, since redirects don't need the
     * log, and clicks are counted from the moment it can.
     */
    suspend fun awaitReady(timeout: Duration): Boolean = log.awaitReady(timeout)

    suspend fun withVisits(page: SnipPage): SnipPage {
        val visits = store.visits(page.items.map { it.slug })
        return page.copy(items = page.items.map { it.copy(visits = visits[it.slug] ?: 0L) })
    }

    suspend fun stats(
        slug: String,
        now: Long = System.currentTimeMillis(),
    ): LinkStats = store.stats(slug, today = LocalDate.ofInstant(Instant.ofEpochMilli(now), ZoneOffset.UTC))

    /** Hands on the clicks the log still holds. */
    override fun close() = log.close()
}
