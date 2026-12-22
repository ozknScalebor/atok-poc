package dev.atok.mobile.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class ApiException(val status: Int, val code: String, message: String) : Exception(message) {
    /** True when the request may succeed later unchanged (network, 5xx, 429). */
    val retryable: Boolean get() = status == 0 || status == 429 || status >= 500
}

val AtokJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

fun defaultHttpClient(engine: HttpClient): HttpClient = engine.config {
    install(ContentNegotiation) { json(AtokJson) }
    install(HttpTimeout) {
        requestTimeoutMillis = 20_000
        connectTimeoutMillis = 10_000
    }
    expectSuccess = false
}

/** Typed client for the ATOK server REST API used by the field app. */
class AtokApi(private val http: HttpClient, private val baseUrl: () -> String, private val token: () -> String?) {

    private fun url(path: String) = baseUrl().trimEnd('/') + path

    private fun HttpRequestBuilder.auth() {
        token()?.let { bearerAuth(it) }
    }

    private suspend inline fun <reified T> HttpResponse.read(): T {
        if (status.isSuccess()) return body()
        val text = runCatching { bodyAsText() }.getOrDefault("")
        val problem = runCatching { AtokJson.decodeFromString(Problem.serializer(), text) }.getOrNull()
        throw ApiException(status.value, problem?.code ?: "HTTP_${status.value}", problem?.detail ?: text.take(200))
    }

    private suspend inline fun <T> guard(block: () -> T): T = try {
        block()
    } catch (e: ApiException) {
        throw e
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        throw ApiException(0, "NETWORK", e.message ?: "network error")
    }

    private suspend inline fun <reified B, reified T> postJson(path: String, body: B): T = guard {
        http.post(url(path)) { auth(); contentType(ContentType.Application.Json); setBody(body) }.read()
    }

    private suspend inline fun <reified T> getJson(path: String): T = guard { http.get(url(path)) { auth() }.read() }

    suspend fun login(req: LoginRequest): LoginChallenge = postJson("/api/auth/login", req)
    suspend fun verifyOtp(challengeId: String, code: String): LoginResult = postJson("/api/auth/otp", OtpRequest(challengeId, code))
    suspend fun me(): UserView = getJson("/api/me")
    suspend fun config(): AppConfig = getJson("/api/me/config")

    suspend fun uploadLocations(points: List<LocationPoint>) {
        postJson<LocationBatch, kotlinx.serialization.json.JsonObject>("/api/tracking/locations", LocationBatch(points))
    }

    suspend fun positions(): List<Position> = getJson("/api/tracking/positions")
    suspend fun sos(lat: Double, lon: Double, note: String?) = guard {
        http.post(url("/api/tracking/sos")) { auth(); contentType(ContentType.Application.Json); setBody(SosRequest(lat, lon, note)) }.read<Unit>()
    }

    suspend fun tasks(mine: Boolean = true): List<Task> = getJson("/api/tasks?mine=$mine")
    suspend fun setTaskStatus(id: String, status: String): Task = guard {
        http.patch(url("/api/tasks/$id/status")) { auth(); contentType(ContentType.Application.Json); setBody(StatusRequest(status)) }.read()
    }

    suspend fun conversations(): List<Conversation> = getJson("/api/conversations")
    suspend fun direct(userId: String): Conversation = postJson("/api/conversations/direct", DirectRequest(userId))
    suspend fun messages(conversationId: String): List<Message> = getJson("/api/conversations/$conversationId/messages")
    suspend fun send(conversationId: String, req: SendMessageRequest): Message = postJson("/api/conversations/$conversationId/messages", req)
    suspend fun receipts(ids: List<String>, status: String) = guard {
        http.post(url("/api/messages/receipts")) { auth(); contentType(ContentType.Application.Json); setBody(ReceiptRequest(ids, status)) }.read<Unit>()
    }
}
