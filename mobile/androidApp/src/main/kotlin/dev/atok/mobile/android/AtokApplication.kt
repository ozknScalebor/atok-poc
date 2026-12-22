package dev.atok.mobile.android

import android.app.Application
import android.content.Context
import com.russhwolf.settings.SharedPreferencesSettings
import dev.atok.mobile.AppController
import dev.atok.mobile.platform.AndroidPlatform

class AtokApplication : Application() {
    val controller: AppController by lazy {
        AppController(SharedPreferencesSettings(getSharedPreferences("atok", Context.MODE_PRIVATE)), AndroidPlatform(this))
    }
}

val Context.atok: AppController get() = (applicationContext as AtokApplication).controller
