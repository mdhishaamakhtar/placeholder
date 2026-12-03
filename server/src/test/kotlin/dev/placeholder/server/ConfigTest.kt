package dev.placeholder.server

import dev.placeholder.server.config.AppConfig
import io.ktor.server.config.MapApplicationConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings that are fine on a laptop but must not reach production: an HTTPS site is taken to be production. */
class ConfigTest {
    private fun config(
        publicBaseUrl: String,
        visitorKey: String = "a-long-random-production-key",
        metricsToken: String? = "scrape-secret",
    ) = AppConfig(
        publicBaseUrl = publicBaseUrl,
        databaseUrl = "jdbc:postgresql://localhost/placeholder",
        databaseUser = "placeholder",
        databasePassword = "placeholder",
        databasePoolSize = 1,
        redisUrl = null,
        webRoot = null,
        createsPerMinute = 1,
        trustProxyHeaders = false,
        clientIpHeader = "X-Forwarded-For",
        proxyHops = 1,
        authPerMinute = 1,
        kafkaBootstrapServers = "localhost:9092",
        kafkaReplicationFactor = 1,
        visitorKey = visitorKey,
        metricsToken = metricsToken,
    )

    @Test
    fun theDevelopmentDefaultsAreFineOverHttp() {
        config("http://localhost:8080", visitorKey = AppConfig.DEV_VISITOR_KEY, metricsToken = null)
    }

    @Test
    fun theDevelopmentVisitorKeyIsRefusedOverHttps() {
        val e =
            assertFailsWith<IllegalArgumentException> {
                config(
                    "https://example.com",
                    visitorKey = AppConfig.DEV_VISITOR_KEY,
                )
            }
        assertTrue("VISITOR_KEY" in e.message.orEmpty(), e.message)
    }

    @Test
    fun metricsMustBeProtectedOverHttps() {
        val e = assertFailsWith<IllegalArgumentException> { config("https://example.com", metricsToken = null) }
        assertTrue("METRICS_TOKEN" in e.message.orEmpty(), e.message)
    }

    /** What application.yaml resolves to, with [kafka] and [redis] as their environment variables were set. */
    private fun fromFile(
        kafka: String,
        redis: String,
    ) = AppConfig.from(
        MapApplicationConfig(
            "placeholder.publicBaseUrl" to "http://localhost:8080",
            "placeholder.database.url" to "jdbc:postgresql://localhost/placeholder",
            "placeholder.database.user" to "placeholder",
            "placeholder.database.password" to "placeholder",
            "placeholder.database.poolSize" to "4",
            "placeholder.redis.url" to redis,
            "placeholder.rateLimit.createsPerMinute" to "30",
            "placeholder.rateLimit.authPerMinute" to "10",
            "placeholder.clientIpHeader" to "X-Forwarded-For",
            "placeholder.proxyHops" to "1",
            "placeholder.kafka.bootstrapServers" to kafka,
            "placeholder.kafka.replicationFactor" to "1",
        ),
    )

    @Test
    fun anEmptyAddressTurnsRedisOrKafkaOff() {
        val both = fromFile(kafka = "kafka:9092", redis = "redis://redis:6379")
        assertEquals("kafka:9092", both.kafkaBootstrapServers)
        assertEquals("redis://redis:6379", both.redisUrl)

        val neither = fromFile(kafka = "", redis = "")
        assertNull(neither.kafkaBootstrapServers)
        assertNull(neither.redisUrl)
    }
}
