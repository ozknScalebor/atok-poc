package dev.atok.mobile.platform

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import dev.atok.mobile.api.defaultHttpClient

class AndroidPlatform(private val context: Context) : PlatformInfo {
    override val name = "ANDROID"
    override val model: String = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
    /** 10.0.2.2 is the host machine as seen from the Android emulator. */
    override val defaultServerUrl = "http://10.0.2.2:8080"
    override fun httpClient(): HttpClient = defaultHttpClient(HttpClient(OkHttp))
    override fun batteryPct(): Int? = (context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)
        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        ?.takeIf { it in 0..100 }
}
