package dev.atok.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.atok.mobile.api.LocationPoint
import dev.atok.mobile.api.Position
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** Raster OSM style for the PoC; production points to the AYDES / national basemap (assumed). */
internal const val OSM_STYLE = """{"version":8,"sources":{"osm":{"type":"raster","tiles":["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],"tileSize":256,"attribution":"© OpenStreetMap contributors"}},"layers":[{"id":"osm","type":"raster","source":"osm"}]}"""

private class MapHolder(val view: MapView) {
    var map: MapLibreMap? = null
    var style: Style? = null
    var centred = false
}

@Composable
actual fun PlatformMap(positions: List<Position>, me: LocationPoint?, modifier: Modifier) {
    val context = LocalContext.current
    val holder = remember {
        MapLibre.getInstance(context)
        MapHolder(MapView(context)).also { h ->
            h.view.onCreate(null)
            h.view.getMapAsync { map ->
                h.map = map
                map.cameraPosition = CameraPosition.Builder().target(LatLng(39.93, 32.86)).zoom(10.0).build()
                map.setStyle(Style.Builder().fromJson(OSM_STYLE)) { style ->
                    style.addSource(GeoJsonSource("personnel"))
                    style.addSource(GeoJsonSource("me"))
                    style.addLayer(
                        CircleLayer("personnel", "personnel").withProperties(
                            PropertyFactory.circleRadius(6f),
                            PropertyFactory.circleColor(
                                Expression.switchCase(Expression.get("online"), Expression.color(0xFF2B9348.toInt()), Expression.color(0xFF8D99AE.toInt())),
                            ),
                            PropertyFactory.circleStrokeColor("#ffffff"),
                            PropertyFactory.circleStrokeWidth(1.5f),
                        ),
                    )
                    style.addLayer(
                        CircleLayer("me", "me").withProperties(
                            PropertyFactory.circleRadius(9f),
                            PropertyFactory.circleColor("#1b6ca8"),
                            PropertyFactory.circleStrokeColor("#ffffff"),
                            PropertyFactory.circleStrokeWidth(3f),
                        ),
                    )
                    h.style = style
                }
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> holder.view.onStart()
                Lifecycle.Event.ON_RESUME -> holder.view.onResume()
                Lifecycle.Event.ON_PAUSE -> holder.view.onPause()
                Lifecycle.Event.ON_STOP -> holder.view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            holder.view.onDestroy()
        }
    }

    AndroidView(factory = { holder.view }, modifier = modifier, update = {
        val style = holder.style ?: return@AndroidView
        style.getSourceAs<GeoJsonSource>("personnel")?.setGeoJson(
            FeatureCollection.fromFeatures(positions.map { p ->
                Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply {
                    addStringProperty("name", p.name)
                    addBooleanProperty("online", p.online)
                }
            }),
        )
        if (me != null) {
            style.getSourceAs<GeoJsonSource>("me")?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(me.lon, me.lat)))
            if (!holder.centred) {
                holder.centred = true
                holder.map?.cameraPosition = CameraPosition.Builder().target(LatLng(me.lat, me.lon)).zoom(13.0).build()
            }
        }
    })
}
