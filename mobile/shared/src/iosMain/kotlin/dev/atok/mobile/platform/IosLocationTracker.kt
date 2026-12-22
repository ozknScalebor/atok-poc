package dev.atok.mobile.platform

import dev.atok.mobile.AppController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObject

/**
 * GNSS tracking with CoreLocation. Background updates need the "location" background mode and
 * "Always" permission (see Info.plist). Fixes are throttled to the interval AYM configures.
 */
@OptIn(ExperimentalForeignApi::class)
class IosLocationTracker(private val controller: AppController) : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager()
    private var lastSentAt = 0.0

    fun start() {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.distanceFilter = 5.0
        manager.pausesLocationUpdatesAutomatically = false
        manager.requestAlwaysAuthorization()
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        manager.startUpdatingLocation()
    }

    fun stop() = manager.stopUpdatingLocation()

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        val now = NSDate().timeIntervalSince1970
        if (now - lastSentAt < controller.trackingIntervalSeconds) return
        lastSentAt = now
        location.coordinate.useContents {
            controller.onFix(
                latitude, longitude,
                location.horizontalAccuracy.takeIf { it >= 0 },
                location.altitude,
                location.speed.takeIf { it >= 0 },
                location.course.takeIf { it >= 0 },
            )
        }
    }
}
