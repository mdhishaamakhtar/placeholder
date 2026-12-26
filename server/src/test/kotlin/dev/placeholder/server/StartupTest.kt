package dev.placeholder.server

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

/** Starts the server the way production does: from application.yaml, through [module]. */
class StartupTest {
    @Test
    fun theServerStartsWhileKafkaIsUnreachable() =
        testApplication {
            val config = TestEnv.config()
            configure("application.yaml") {
                put("placeholder.publicBaseUrl", config.publicBaseUrl)
                put("placeholder.database.url", config.databaseUrl)
                put("placeholder.database.user", config.databaseUser)
                put("placeholder.database.password", config.databasePassword)
                put("placeholder.redis.url", config.redisUrl.orEmpty())
                put("placeholder.kafka.bootstrapServers", "localhost:1")
            }
            startApplication()

            assertEquals(HttpStatusCode.OK, client.get("/health").status)
        }
}
