package dev.atok.mobile.geo

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Coordinate systems required by the specification: WGS84, ITRF96 (TUREF TM), UTM and MGRS. */
enum class CoordinateFormat { WGS84_DD, WGS84_DMS, UTM, MGRS, TUREF_TM }

data class Projected(val zone: Int, val easting: Double, val northing: Double, val epsg: Int)

private data class Ellipsoid(val a: Double, val f: Double)

private val WGS84 = Ellipsoid(6378137.0, 1 / 298.257223563)
private val GRS80 = Ellipsoid(6378137.0, 1 / 298.257222101)

private fun Double.rad() = this * kotlin.math.PI / 180.0

/** Transverse Mercator forward projection (Snyder, USGS PP 1395, eq. 8-9 … 8-10). */
private fun transverseMercator(
    lat: Double, lon: Double, lon0: Double, k0: Double, falseEasting: Double, falseNorthing: Double, e: Ellipsoid,
): Pair<Double, Double> {
    val e2 = e.f * (2 - e.f)
    val ep2 = e2 / (1 - e2)
    val phi = lat.rad()
    val n = e.a / sqrt(1 - e2 * sin(phi).pow(2))
    val t = tan(phi).pow(2)
    val c = ep2 * cos(phi).pow(2)
    val a = cos(phi) * (lon - lon0).rad()
    val e4 = e2 * e2
    val e6 = e4 * e2
    val m = e.a * ((1 - e2 / 4 - 3 * e4 / 64 - 5 * e6 / 256) * phi -
        (3 * e2 / 8 + 3 * e4 / 32 + 45 * e6 / 1024) * sin(2 * phi) +
        (15 * e4 / 256 + 45 * e6 / 1024) * sin(4 * phi) -
        (35 * e6 / 3072) * sin(6 * phi))
    val x = falseEasting + k0 * n * (a + (1 - t + c) * a.pow(3) / 6 + (5 - 18 * t + t * t + 72 * c - 58 * ep2) * a.pow(5) / 120)
    val y = falseNorthing + k0 * (m + n * tan(phi) * (a * a / 2 + (5 - t + 9 * c + 4 * c * c) * a.pow(4) / 24 +
        (61 - 58 * t + t * t + 600 * c - 330 * ep2) * a.pow(6) / 720))
    return x to y
}

object Coordinates {

    fun utmZone(lat: Double, lon: Double): Int {
        // Norway / Svalbard exceptions are outside Türkiye and ignored in the PoC.
        return (floor((lon + 180) / 6).toInt() + 1).coerceIn(1, 60)
    }

    fun toUtm(lat: Double, lon: Double): Projected {
        val zone = utmZone(lat, lon)
        val south = lat < 0
        val (x, y) = transverseMercator(lat, lon, zone * 6.0 - 183, 0.9996, 500_000.0, if (south) 10_000_000.0 else 0.0, WGS84)
        return Projected(zone, x, y, (if (south) 32700 else 32600) + zone)
    }

    /**
     * TUREF / TM 3° zones (ITRF96 based, GRS80): EPSG:5253 (27°E) … EPSG:5259 (45°E). TUREF follows ITRF96,
     * which is within decimetres of WGS84 here, so no datum shift is applied (same as the web console).
     */
    fun toTurefTm(lat: Double, lon: Double): Projected {
        val cm = ((lon / 3).roundToInt() * 3).coerceIn(27, 45)
        val (x, y) = transverseMercator(lat, lon, cm.toDouble(), 1.0, 500_000.0, 0.0, GRS80)
        return Projected(cm, x, y, 5253 + (cm - 27) / 3)
    }

    private const val LAT_BANDS = "CDEFGHJKLMNPQRSTUVWXX"
    private const val COLUMN_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val ROW_LETTERS = "ABCDEFGHJKLMNPQRSTUV"

    /** MGRS with 1 m precision, e.g. "36S VK 87532 18973". */
    fun toMgrs(lat: Double, lon: Double): String {
        require(lat in -80.0..84.0) { "MGRS UTM zones cover 80°S – 84°N" }
        val utm = toUtm(lat, lon)
        val band = LAT_BANDS[((lat + 80) / 8).toInt().coerceIn(0, 20)]
        val set = (utm.zone - 1) % 6
        val colIndex = floor(utm.easting / 100_000).toInt() - 1 + (set % 3) * 8
        val column = COLUMN_LETTERS[colIndex % 24]
        val rowOffset = if (set % 2 == 1) 5 else 0
        val row = ROW_LETTERS[(floor(utm.northing / 100_000).toInt() + rowOffset) % 20]
        val e = (utm.easting % 100_000).toLong().toString().padStart(5, '0')
        val n = (utm.northing % 100_000).toLong().toString().padStart(5, '0')
        return "${utm.zone}$band $column$row $e $n"
    }

    fun dms(lat: Double, lon: Double): String = "${part(lat, 'N', 'S')} ${part(lon, 'E', 'W')}"

    private fun part(value: Double, pos: Char, neg: Char): String {
        val totalTenths = (abs(value) * 36000).roundToLong()
        val deg = totalTenths / 36000
        val min = (totalTenths % 36000) / 600
        val tenths = totalTenths % 600
        val sec = "${tenths / 10}.${tenths % 10}".padStart(4, '0')
        return "$deg°${min.toString().padStart(2, '0')}′$sec″${if (value >= 0) pos else neg}"
    }

    fun format(lat: Double, lon: Double, format: CoordinateFormat): String = when (format) {
        CoordinateFormat.WGS84_DD -> "${fixed(lat, 6)}, ${fixed(lon, 6)}"
        CoordinateFormat.WGS84_DMS -> dms(lat, lon)
        CoordinateFormat.UTM -> toUtm(lat, lon).let { "${it.zone}${if (lat < 0) 'S' else 'N'} ${it.easting.roundToLong()}E ${it.northing.roundToLong()}N" }
        CoordinateFormat.MGRS -> toMgrs(lat, lon)
        CoordinateFormat.TUREF_TM -> toTurefTm(lat, lon).let { "EPSG:${it.epsg} Y=${fixed(it.easting, 2)} X=${fixed(it.northing, 2)}" }
    }

    fun fixed(v: Double, digits: Int): String {
        val factor = 10.0.pow(digits)
        val r = (abs(v) * factor).roundToLong()
        val whole = r / factor.toLong()
        val frac = (r % factor.toLong()).toString().padStart(digits, '0')
        return "${if (v < 0 && r != 0L) "-" else ""}$whole.$frac"
    }
}
