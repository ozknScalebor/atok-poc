package dev.atok.server.shared.geo;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoUtilsTest {

    @Test
    void measuresAnkaraToIstanbul() {
        double d = GeoUtils.distanceM(39.9334, 32.8597, 41.0082, 28.9784);

        assertThat(d / 1000).isCloseTo(350.0, within(5.0));
    }

    @Test
    void circlePolygonContainsItsCentreAndHasTheRightRadius() {
        Map<String, Object> circle = GeoUtils.circlePolygon(32.85, 39.92, 1000);

        var jts = GeoUtils.toJts(circle);
        @SuppressWarnings("unchecked")
        List<Double> first = ((List<List<List<Double>>>) circle.get("coordinates")).getFirst().getFirst();

        assertThat(jts.isValid()).isTrue();
        assertThat(jts.contains(GeoUtils.point(32.85, 39.92))).isTrue();
        assertThat(GeoUtils.distanceM(39.92, 32.85, first.get(1), first.get(0))).isCloseTo(1000, within(1.0));
    }

    @Test
    void closesOpenRings() {
        var jts = GeoUtils.toJts(Map.of("type", "Polygon",
                "coordinates", List.of(List.of(List.of(0, 0), List.of(1, 0), List.of(1, 1)))));

        assertThat(jts.isValid()).isTrue();
        assertThat(jts.getCoordinates()).hasSize(4);
    }
}
