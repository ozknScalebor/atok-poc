package dev.atok.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.atok.mobile.api.LocationPoint
import dev.atok.mobile.api.Position

/** Native map: MapLibre on Android, MapKit on iOS. */
@Composable
expect fun PlatformMap(positions: List<Position>, me: LocationPoint?, modifier: Modifier)
