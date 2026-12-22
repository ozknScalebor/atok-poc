package dev.atok.server;

import dev.atok.server.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

class TrackingIntegrationTest extends IntegrationTest {

    @Test
    void operatorsSeeEveryoneAndFieldUsersOnlyTheirTeam() throws Exception {
        String afad = token("field.afad");
        String ngo = token("field.ngo");
        String operator = token("aym.operator");
        post(afad, 39.9301, 32.8601);
        post(ngo, 39.9302, 32.8602);

        assertThat(ids(getJson("/api/tracking/positions", operator))).contains("P900003", "P900004");
        assertThat(ids(getJson("/api/tracking/positions", ngo))).contains("P900004").doesNotContain("P900003");
    }

    @Test
    void returnsNearestPersonnelOrderedByDistance() throws Exception {
        String a = token("user00030");
        String b = token("user00031");
        post(a, 41.0001, 29.0001);
        post(b, 41.0100, 29.0100);

        JsonNode result = getJson("/api/tracking/nearest?lat=41.0&lon=29.0&limit=2", token("aym.operator"));

        assertThat(result.get(0).get("id").asString()).isEqualTo("P000030");
        assertThat(result.get(0).get("distanceM").asDouble()).isLessThan(result.get(1).get("distanceM").asDouble());
    }

    @Test
    void raisesGeofenceEnterAndExitAlertsAndPreparesAydesProducts() throws Exception {
        String operator = token("aym.operator");
        postJson("/api/geofences", operator,
                "{\"name\":\"Collapse zone\",\"centerLon\":30.5,\"centerLat\":37.5,\"radiusM\":300}");
        String field = token("user00040");

        post(field, 37.52, 30.52);
        post(field, 37.5001, 30.5001);
        post(field, 37.53, 30.53);

        JsonNode alerts = getJson("/api/geofences/alerts", operator);
        assertThat(alerts.findValuesAsString("transition")).contains("ENTER", "EXIT");
        JsonNode outbox = getJson("/api/interop/outbox?type=GEOFENCE_ALERT", operator);
        assertThat(outbox.get("items").findValuesAsString("status")).isNotEmpty().allMatch(s -> s.equals("HELD_DRY_RUN"));
    }

    @Test
    void rejectsOversizedBatches() throws Exception {
        String field = token("user00041");
        StringBuilder sb = new StringBuilder("{\"points\":[");
        for (int i = 0; i < 501; i++) {
            sb.append(i == 0 ? "" : ",").append("{\"lat\":39,\"lon\":32}");
        }
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/tracking/locations")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(sb + "]}"), field)
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
    }

    private void post(String token, double lat, double lon) throws Exception {
        postJson("/api/tracking/locations", token, "{\"points\":[{\"lat\":%s,\"lon\":%s,\"accuracyM\":5}]}".formatted(lat, lon));
    }

    private static java.util.List<String> ids(JsonNode list) {
        return list.findValuesAsString("id");
    }
}
