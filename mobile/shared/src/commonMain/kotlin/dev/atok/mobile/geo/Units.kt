package dev.atok.mobile.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class LengthUnit(val metres: Double, val label: String) { M(1.0, "m"), KM(1000.0, "km"), MI(1609.344, "mi"), NMI(1852.0, "nmi") }

/** 1 dönüm = 1,000 m² (metric decare used in Türkiye). */
enum class AreaUnit(val squareMetres: Double, val label: String) { M2(1.0, "m²"), KM2(1_000_000.0, "km²"), HA(10_000.0, "ha"), DONUM(1000.0, "dönüm") }

object Measure {
    private const val EARTH_RADIUS_M = 6_371_008.8

    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = kotlin.math.PI / 180
        val dLat = (lat2 - lat1) * r
        val dLon = (lon2 - lon1) * r
        val h = sin(dLat / 2).pow(2) + cos(lat1 * r) * cos(lat2 * r) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h))
    }

    fun convert(metres: Double, unit: LengthUnit) = metres / unit.metres
    fun convert(squareMetres: Double, unit: AreaUnit) = squareMetres / unit.squareMetres
}
