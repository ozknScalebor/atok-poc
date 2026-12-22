package dev.atok.mobile

import dev.atok.mobile.geo.AreaUnit
import dev.atok.mobile.geo.LengthUnit
import dev.atok.mobile.geo.Measure
import dev.atok.mobile.i18n.English
import dev.atok.mobile.i18n.Language
import dev.atok.mobile.i18n.Turkish
import dev.atok.mobile.i18n.fmt
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnitsAndStringsTest {

    @Test
    fun convertsUnits() {
        assertEquals(1.0, Measure.convert(1852.0, LengthUnit.NMI))
        assertEquals(1.0, Measure.convert(1609.344, LengthUnit.MI))
        assertEquals(1.0, Measure.convert(1000.0, AreaUnit.DONUM))
        assertEquals(1.0, Measure.convert(10_000.0, AreaUnit.HA))
    }

    @Test
    fun haversineDistance() {
        // one degree of longitude on the equator ≈ 111.2 km
        assertTrue(abs(Measure.distanceM(0.0, 0.0, 0.0, 1.0) - 111_195.0) < 10)
    }

    @Test
    fun translationsCoverTheSameErrorCodesAndStatuses() {
        assertEquals(English.errors.keys, Turkish.errors.keys)
        assertEquals(English.taskStatus.keys, Turkish.taskStatus.keys)
    }

    @Test
    fun placeholdersMatch() {
        val pattern = Regex("%[sd]")
        listOf(
            English.otpHint to Turkish.otpHint,
            English.pendingUploads to Turkish.pendingUploads,
            English.trackingOn to Turkish.trackingOn,
            English.license to Turkish.license,
        ).forEach { (en, tr) -> assertEquals(pattern.findAll(en).count(), pattern.findAll(tr).count(), en) }
    }

    @Test
    fun formatsPlaceholders() {
        assertEquals("Waiting to upload: 3 positions, 1 messages", English.pendingUploads.fmt(3, 1))
        assertEquals(Language.TR, Language.fromCode("tr-TR"))
        assertEquals(Language.EN, Language.fromCode("de"))
    }
}
