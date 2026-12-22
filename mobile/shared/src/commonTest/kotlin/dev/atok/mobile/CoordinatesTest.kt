package dev.atok.mobile

import dev.atok.mobile.geo.CoordinateFormat
import dev.atok.mobile.geo.Coordinates
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Reference values were produced by proj4 and the mgrs library (the web console), i.e. independent code. */
class CoordinatesTest {

    private fun near(expected: Double, actual: Double, tolerance: Double = 0.02) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected but was $actual")

    @Test
    fun utmMatchesProj4() {
        val u = Coordinates.toUtm(39.92077, 32.85411)
        assertEquals(36, u.zone)
        assertEquals(32636, u.epsg)
        near(487_532.49, u.easting)
        near(4_418_973.71, u.northing)

        val south = Coordinates.toUtm(-33.9, 18.4)
        assertEquals(32734, south.epsg)
        near(259_583.22, south.easting)
        near(6_245_888.05, south.northing)
    }

    @Test
    fun turefTmMatchesProj4() {
        val ankara = Coordinates.toTurefTm(39.92077, 32.85411)
        assertEquals(5255, ankara.epsg)
        near(487_527.50, ankara.easting)
        near(4_420_742.01, ankara.northing)

        val istanbul = Coordinates.toTurefTm(41.0082, 28.9784)
        assertEquals(5254, istanbul.epsg)
        near(414_057.51, istanbul.easting)
        near(4_541_986.71, istanbul.northing)

        assertEquals(5256, Coordinates.toTurefTm(36.2, 36.16).epsg)
    }

    @Test
    fun mgrsMatchesReferenceLibrary() {
        assertEquals("36S VK 87532 18973", Coordinates.toMgrs(39.92077, 32.85411))
        assertEquals("35T PF 66370 41552", Coordinates.toMgrs(41.0082, 28.9784))
        assertEquals("37S BA 44653 09871", Coordinates.toMgrs(36.2, 36.16))
        assertEquals("34H BH 59583 45888", Coordinates.toMgrs(-33.9, 18.4))
    }

    @Test
    fun degreesMinutesSeconds() {
        assertEquals("39°55′14.8″N 32°51′14.8″E", Coordinates.dms(39.92077, 32.85411))
        assertEquals("33°54′00.0″S 18°24′00.0″E", Coordinates.dms(-33.9, 18.4))
    }

    @Test
    fun formatsEveryFormat() {
        assertEquals("39.920770, 32.854110", Coordinates.format(39.92077, 32.85411, CoordinateFormat.WGS84_DD))
        assertEquals("36N 487532E 4418974N", Coordinates.format(39.92077, 32.85411, CoordinateFormat.UTM))
        assertTrue(Coordinates.format(39.92077, 32.85411, CoordinateFormat.TUREF_TM).startsWith("EPSG:5255 "))
    }
}
