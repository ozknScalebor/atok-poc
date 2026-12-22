package dev.atok.mobile

import com.russhwolf.settings.MapSettings
import dev.atok.mobile.api.ApiException
import dev.atok.mobile.api.AtokJson
import dev.atok.mobile.api.LocationBatch
import dev.atok.mobile.api.defaultHttpClient
import dev.atok.mobile.outbox.PersistentQueue
import dev.atok.mobile.platform.PlatformInfo
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OutboxAndControllerTest {

    @Test
    fun queueSurvivesRestartAndKeepsItemsOnRetryableFailure() = runTest {
        val settings = MapSettings()
        val q = PersistentQueue(settings, "q", String.serializer(), capacity = 100)
        (1..5).forEach { q.add("item$it") }

        val failing = q.drain(2) { throw ApiException(0, "NETWORK", "offline") }
        assertEquals(0, failing)

        // a new queue instance over the same storage (app restarted) still has everything
        val reopened = PersistentQueue(settings, "q", String.serializer(), capacity = 100)
        assertEquals(5, reopened.size.value)
        val sent = mutableListOf<String>()
        assertEquals(5, reopened.drain(2) { sent += it })
        assertEquals(listOf("item1", "item2", "item3", "item4", "item5"), sent)
        assertEquals(0, reopened.size.value)
    }

    @Test
    fun permanentRejectionDoesNotBlockTheQueue() = runTest {
        val q = PersistentQueue(MapSettings(), "q", String.serializer(), capacity = 100)
        listOf("bad", "good").forEach { q.add(it) }
        val sent = mutableListOf<String>()
        q.drain(1) { batch -> if (batch.single() == "bad") throw ApiException(400, "INVALID", "bad") else sent += batch }
        assertEquals(listOf("good"), sent)
        assertEquals(0, q.size.value)
    }

    @Test
    fun capacityDropsOldestItems() = runTest {
        val q = PersistentQueue(MapSettings(), "q", String.serializer(), capacity = 3)
        (1..5).forEach { q.add("$it") }
        assertEquals(listOf("3", "4", "5"), q.snapshot())
    }

    private class FakePlatform(private val engine: MockEngine) : PlatformInfo {
        override val name = "ANDROID"
        override val model = "test"
        override val defaultServerUrl = "http://atok.test"
        override fun httpClient(): HttpClient = defaultHttpClient(HttpClient(engine))
        override fun batteryPct(): Int = 80
    }

    private fun json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        Triple(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    @Test
    fun signsInAndUploadsQueuedFixesWhenTheServerComesBack() = runTest {
        var serverUp = false
        val uploaded = mutableListOf<Int>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val (body, status, headers) = when {
                path == "/api/auth/login" -> json("""{"challengeId":"c1","maskedPhone":"+90 5** *** ** 12","devOtp":"123456"}""")
                path == "/api/auth/otp" -> json("""{"accessToken":"tok","user":{"id":"P000001","username":"user00001","displayName":"Field User"}}""")
                path == "/api/tracking/locations" && !serverUp -> json("""{"code":"DOWN"}""", HttpStatusCode.ServiceUnavailable)
                path == "/api/tracking/locations" -> {
                    val batch = AtokJson.decodeFromString(LocationBatch.serializer(), (request.body as TextContent).text)
                    uploaded += batch.points.size
                    json("""{"accepted":${batch.points.size}}""")
                }
                path == "/api/me/config" -> json("""{"locationIntervalSeconds":30}""")
                else -> json("[]")
            }
            respond(body, status, headers)
        }
        val scope = CoroutineScope(SupervisorJob())
        val controller = AppController(MapSettings(), FakePlatform(engine), scope)
        try {
            val challenge = controller.login("user00001", "secret")
            assertEquals("123456", challenge.devOtp)
            controller.verifyOtp(challenge, "123456")
            assertNotNull(controller.session.value)

            controller.outboxes.locations.add(dev.atok.mobile.api.LocationPoint(39.9, 32.8, recordedAt = "2026-12-22T10:00:00Z"))
            controller.outboxes.locations.add(dev.atok.mobile.api.LocationPoint(39.91, 32.81, recordedAt = "2026-12-22T10:01:00Z"))

            assertFalse(controller.flush())
            assertFalse(controller.online.value)
            assertEquals(2, controller.outboxes.locations.size.value)

            serverUp = true
            assertTrue(controller.flush())
            assertEquals(listOf(2), uploaded)
            assertEquals(0, controller.outboxes.locations.size.value)
        } finally {
            scope.cancel()
        }
    }
}
