package dev.placeholder.server

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

/** Starts the server the way production does: from application.yaml, through [module]. */
class StartupTest {
    @Test
    fun theServerStartsWhileKafkaRefusesConnections() = assertStartsWithKafkaAt("localhost:1")

    /** What a stopped container looks like: its name is gone from DNS too. */
    @Test
    fun theServerStartsWhileKafkasNameDoesNotResolve() = assertStartsWithKafkaAt("kafka.invalid:9092")

    private fun assertStartsWithKafkaAt(bootstrapServers: String) =
        testApplication {
            val config = TestEnv.config()
            configure("application.yaml") {
                put("placeholder.publicBaseUrl", config.publicBaseUrl)
                put("placeholder.database.url", config.databaseUrl)
                put("placeholder.database.user", config.databaseUser)
                put("placeholder.database.password", config.databasePassword)
                put("placeholder.redis.url", config.redisUrl.orEmpty())
                put("placeholder.kafka.bootstrapServers", bootstrapServers)
            }
            startApplication()

            assertEquals(HttpStatusCode.OK, client.get("/health").status)
        }
}
