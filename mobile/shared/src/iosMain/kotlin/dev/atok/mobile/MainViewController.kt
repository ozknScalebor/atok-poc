package dev.atok.mobile

import androidx.compose.ui.window.ComposeUIViewController
import com.russhwolf.settings.NSUserDefaultsSettings
import dev.atok.mobile.platform.IosLocationTracker
import dev.atok.mobile.platform.IosPlatform
import dev.atok.mobile.ui.App
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

private val controller: AppController by lazy {
    AppController(NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults), IosPlatform())
}

private val tracker: IosLocationTracker by lazy { IosLocationTracker(controller).also { it.start() } }

/** Entry point used by the Swift app (iosApp/iosApp/ContentView.swift). */
fun MainViewController(): UIViewController {
    tracker // start GNSS updates
    return ComposeUIViewController { App(controller) }
}
