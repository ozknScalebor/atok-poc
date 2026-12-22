package dev.atok.server;

import dev.atok.contracts.ContractValidator;
import dev.atok.server.interop.OutboundService;
import dev.atok.server.shared.AtokProperties.OutboundMode;
import dev.atok.server.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every product ATOK prepares or serves must match the AYDES contract. */
class InteropIntegrationTest extends IntegrationTest {

    private final ContractValidator validator = new ContractValidator();

    @Autowired
    OutboundService outbound;

    @Test
    void everyPreparedProductMatchesTheContract() throws Exception {
        String op = token("aym.admin");
        postJson("/api/symbols/placements", op, "{\"symbolCode\":\"COLLAPSED_BUILDING\",\"lat\":39.92,\"lon\":32.85,\"label\":\"Block C\"}");
        postJson("/api/drawings", op, """
                {"name":"Sector A","kind":"CIRCLE","geometry":{"type":"Polygon","coordinates":[[[32.85,39.92],[32.86,39.92],[32.86,39.93],[32.85,39.92]]]},
                 "style":{"strokeColor":"#D32F2F","strokeWidth":2,"fillColor":"#D32F2F","fillOpacity":0.2,"unknownKey":1},
                 "sourceParameters":{"center":[32.855,39.925],"radiusM":500}}""");
        postJson("/api/drawings", op, """
                {"name":"Advance","kind":"ARROW","geometry":{"type":"LineString","coordinates":[[32.85,39.92],[32.86,39.93]]},
                 "style":{"strokeColor":"#1565C0","strokeWidth":3,"strokeDash":[4,2]},"sourceParameters":{"arrowHead":"END"}}""");
        call(multipart("/api/media").file(new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, 1, 2}))
                .param("lat", "39.92").param("lon", "32.85").param("capturedAt", "2026-12-22T10:00:00Z"), op)
                .andExpect(status().isOk());
        postJson("/api/tracking/locations", op, "{\"points\":[{\"lat\":39.93,\"lon\":32.86}]}");
        getJson("/api/tracking/nearest?lat=39.93&lon=32.86&publish=true", op);
        postJson("/api/interop/products/operation-summary", op, "");

        JsonNode items = getJson("/api/interop/outbox?size=200", op).get("items");

        assertThat(items.findValuesAsString("productType"))
                .contains("SYMBOL", "TACTICAL_DRAWING", "MEDIA", "ANALYSIS_RESULT", "OPERATION_SUMMARY");
        assertThat(items.findValuesAsString("status")).doesNotContain("INVALID");
        for (JsonNode item : items) {
            String payload = call(get("/api/interop/outbox/" + item.get("id").asString()), op)
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(validator.validateOutbound(payload)).as(item.get("productType").asString()).isEmpty();
        }
    }

    @Test
    void servesLocationProductsToAydesWithTheServiceKey() throws Exception {
        String field = token("user00060");
        postJson("/api/tracking/locations", field, """
                {"points":[{"lat":39.90,"lon":32.80,"recordedAt":"2026-12-22T10:00:00Z"},{"lat":39.91,"lon":32.81,"recordedAt":"2026-12-22T10:01:00Z"}]}""");

        String current = mvc.perform(get("/ogc/products/current-location").header("X-Api-Key", "dev-atok-service-key"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String track = mvc.perform(get("/ogc/products/location-history/P000060").header("X-Api-Key", "dev-atok-service-key"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(validator.validateOutbound(current)).isEmpty();
        assertThat(validator.validateOutbound(track)).isEmpty();
        mvc.perform(get("/ogc/products/current-location")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ogc/collections/personnel-locations/items").header("X-Api-Key", "dev-atok-service-key"))
                .andExpect(status().isOk());
    }

    @Test
    void sendsHeldProductsOnlyAfterSwitchingToSendMode() throws Exception {
        String admin = token("aym.admin");
        postJson("/api/symbols/placements", admin, "{\"symbolCode\":\"FIRE\",\"lat\":39.9,\"lon\":32.9}");
        outbound.dispatch();
        int before = aydes.pushed.size();

        try {
            call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/interop/outbound-mode")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .content("{\"mode\":\"SEND\",\"releaseHeld\":true}"), admin).andExpect(status().isOk());
            outbound.dispatch();
        } finally {
            outbound.setMode(OutboundMode.DRY_RUN, false);
        }

        assertThat(aydes.pushed.size()).isGreaterThan(before);
        assertThat(getJson("/api/interop/outbox?status=SENT", admin).get("total").asLong()).isPositive();
    }

    @Test
    void keepsServingCachedLayersWhileAydesIsDownAndFailsCleanlyOtherwise() throws Exception {
        String op = token("aym.operator");
        getJson("/api/reference/layers/assembly-areas", op);

        aydes.available = false;

        call(get("/api/reference/layers/assembly-areas"), op).andExpect(status().isOk())
                .andExpect(header().exists("X-Atok-Synced-At"));
        call(get("/api/reference/layers/depots"), op).andExpect(status().isServiceUnavailable());
        call(get("/api/tracking/stats"), op).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"field.afad\",\"password\":\"Atok.2026!\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void exportsDrawingStyleAsSld() throws Exception {
        String op = token("aym.operator");
        JsonNode d = postJson("/api/drawings", op, """
                {"name":"Zone","kind":"POLYGON","geometry":{"type":"Polygon","coordinates":[[[32.85,39.92],[32.86,39.92],[32.86,39.93],[32.85,39.92]]]},
                 "style":{"strokeColor":"#00FF00","fillOpacity":0.5}}""");

        String sld = call(get("/api/drawings/" + d.get("id").asString() + "/sld"), op).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(sld).contains("PolygonSymbolizer").contains("#00FF00");
    }
}
