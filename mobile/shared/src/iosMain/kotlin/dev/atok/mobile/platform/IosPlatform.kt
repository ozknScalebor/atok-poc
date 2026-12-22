package dev.atok.mobile.platform

import dev.atok.mobile.api.defaultHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import platform.UIKit.UIDevice

class IosPlatform : PlatformInfo {
    override val name = "IOS"
    override val model: String = UIDevice.currentDevice.let { "${it.model} (${it.systemName} ${it.systemVersion})" }
    /** The iOS simulator reaches the host machine on localhost. */
    override val defaultServerUrl = "http://localhost:8080"
    override fun httpClient(): HttpClient = defaultHttpClient(HttpClient(Darwin))
    override fun batteryPct(): Int? {
        val device = UIDevice.currentDevice
        device.batteryMonitoringEnabled = true
        val level = device.batteryLevel
        return if (level < 0f) null else (level * 100).toInt()
    }
}
