package dev.atok.mobile.platform

import io.ktor.client.HttpClient
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Platform facts the shared code needs. */
interface PlatformInfo {
    /** ANDROID or IOS, as the server expects in the login request. */
    val name: String
    val model: String
    /** Default server for local development (emulator / simulator reaching the host machine). */
    val defaultServerUrl: String
    fun httpClient(): HttpClient
    fun batteryPct(): Int?
}

@OptIn(ExperimentalTime::class)
fun nowIso(): String = Clock.System.now().toString()

@OptIn(ExperimentalTime::class)
fun nowEpochMs(): Long = Clock.System.now().toEpochMilliseconds()

@OptIn(ExperimentalUuidApi::class)
fun newId(): String = Uuid.random().toString()
