package dev.atok.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import dev.atok.mobile.api.LocationPoint
import dev.atok.mobile.api.Position
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun PlatformMap(positions: List<Position>, me: LocationPoint?, modifier: Modifier) {
    val state = remember { object { var centred = false } }
    UIKitView(
        factory = {
            MKMapView().apply {
                showsUserLocation = true
                setRegion(MKCoordinateRegionMakeWithDistance(CLLocationCoordinate2DMake(39.93, 32.86), 20_000.0, 20_000.0), animated = false)
            }
        },
        modifier = modifier,
        update = { map ->
            map.removeAnnotations(map.annotations.filterIsInstance<MKPointAnnotation>())
            positions.forEach { p ->
                map.addAnnotation(MKPointAnnotation().apply {
                    setCoordinate(CLLocationCoordinate2DMake(p.lat, p.lon))
                    setTitle(p.name)
                    setSubtitle(p.teamName)
                })
            }
            if (me != null && !state.centred) {
                state.centred = true
                map.setRegion(MKCoordinateRegionMakeWithDistance(CLLocationCoordinate2DMake(me.lat, me.lon), 3_000.0, 3_000.0), animated = true)
            }
        },
    )
}
