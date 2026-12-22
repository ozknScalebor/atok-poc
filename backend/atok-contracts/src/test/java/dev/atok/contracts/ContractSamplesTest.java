package dev.atok.contracts;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ContractSamplesTest {

    private final ContractValidator validator = new ContractValidator();

    @ParameterizedTest(name = "outbound sample {0} matches the envelope schema")
    @ValueSource(strings = {
            "current-location", "location-history", "symbol", "tactical-drawing", "task",
            "geofence-alert", "media", "analysis-result", "operation-summary"})
    void outboundSamplesAreValid(String name) {
        String json = read("samples/aydes/v1/outbound/" + name + ".json");

        assertThat(validator.validateOutbound(json)).isEmpty();
    }

    @ParameterizedTest(name = "inbound sample {0} matches its schema")
    @ValueSource(strings = {"personnel", "institution", "incident", "symbol-set", "task", "feature-collection"})
    void inboundSamplesAreValid(String name) {
        String json = read("samples/aydes/v1/inbound/" + name + ".json");

        assertThat(validator.validate("inbound/" + name + ".schema.json", json)).isEmpty();
    }

    @Test
    void rejectsPayloadThatDoesNotMatchProductType() {
        String json = read("samples/aydes/v1/outbound/symbol.json")
                .replace("\"productType\": \"SYMBOL\"", "\"productType\": \"TASK\"");

        assertThat(validator.validateOutbound(json)).isNotEmpty();
    }

    @Test
    void rejectsLatitudeOutOfRange() {
        String json = read("samples/aydes/v1/outbound/geofence-alert.json")
                .replace("39.921", "139.921");

        assertThat(validator.validateOutbound(json)).anyMatch(m -> m.contains("maximum"));
    }

    @Test
    void rejectsUnknownCrsAndMissingIncidentId() {
        String json = read("samples/aydes/v1/outbound/media.json")
                .replace("OGC:CRS84", "EPSG:5254")
                .replace("\"commonIncidentId\": \"TR-2026-EQ-000123\",", "");

        assertThat(validator.validateOutbound(json))
                .anyMatch(m -> m.contains("crs"))
                .anyMatch(m -> m.contains("commonIncidentId"));
    }

    private static String read(String path) {
        try (InputStream in = ContractSamplesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(in).as(path).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
