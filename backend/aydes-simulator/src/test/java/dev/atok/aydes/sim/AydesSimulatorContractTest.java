package dev.atok.aydes.sim;

import dev.atok.contracts.ContractValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Provider-side contract tests: every simulated AYDES response must match the published inbound schemas. */
@SpringBootTest(properties = "spring.config.name=" + AydesSimulatorApplication.CONFIG_NAME)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AydesSimulatorContractTest {

    private static final String KEY = "dev-aydes-key";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private final ContractValidator validator = new ContractValidator();

    @Test
    void personnelRecordMatchesSchema() throws Exception {
        String body = getJson("/identity/v1/users/user00001");

        assertThat(validator.validate("inbound/personnel.schema.json", body)).isEmpty();
    }

    @Test
    void everyInstitutionMatchesSchema() throws Exception {
        JsonNode list = mapper.readTree(getJson("/organization/v1/institutions"));

        assertThat(list.size()).isGreaterThan(10);
        for (JsonNode node : list) {
            assertThat(validator.validate("inbound/institution.schema.json", node.toString())).isEmpty();
        }
    }

    @Test
    void everyIncidentMatchesSchema() throws Exception {
        for (JsonNode node : mapper.readTree(getJson("/incident/v1/incidents"))) {
            assertThat(validator.validate("inbound/incident.schema.json", node.toString())).isEmpty();
        }
    }

    @Test
    void symbolSetMatchesSchema() throws Exception {
        assertThat(validator.validate("inbound/symbol-set.schema.json", getJson("/symbology/v1/symbol-sets/default")))
                .isEmpty();
    }

    @Test
    void everyTaskMatchesSchema() throws Exception {
        JsonNode tasks = mapper.readTree(getJson("/task/v1/tasks"));

        assertThat(tasks.size()).isEqualTo(30);
        for (JsonNode node : tasks) {
            assertThat(validator.validate("inbound/task.schema.json", node.toString())).isEmpty();
        }
    }

    @Test
    void everyGisLayerIsValidGeoJson() throws Exception {
        for (String layer : new String[] {"assembly-areas", "shelters", "depots", "active-faults", "risk-zones"}) {
            String body = getJson("/gis/v1/collections/" + layer + "/items");
            assertThat(validator.validate("inbound/feature-collection.schema.json", body)).as(layer).isEmpty();
        }
    }

    @Test
    void authenticatesWithDirectoryPasswordAndRejectsInactiveUsers() throws Exception {
        String ok = postJson("/identity/v1/authenticate", "{\"username\":\"field.afad\",\"password\":\"Atok.2026!\"}");
        String bad = postJson("/identity/v1/authenticate", "{\"username\":\"field.afad\",\"password\":\"wrong\"}");
        String inactive = postJson("/identity/v1/authenticate", "{\"username\":\"inactive.user\",\"password\":\"Atok.2026!\"}");
        String unknown = postJson("/identity/v1/authenticate", "{\"username\":\"nobody\",\"password\":\"x\"}");

        assertThat(mapper.readTree(ok).get("valid").asBoolean()).isTrue();
        assertThat(mapper.readTree(bad).get("reason").asString()).isEqualTo("BAD_CREDENTIALS");
        assertThat(mapper.readTree(inactive).get("reason").asString()).isEqualTo("INACTIVE");
        assertThat(mapper.readTree(unknown).get("reason").asString()).isEqualTo("NOT_REGISTERED");
    }

    @Test
    void rejectsCallsWithoutApiKey() throws Exception {
        mvc.perform(get("/incident/v1/incidents")).andExpect(status().isUnauthorized());
    }

    @Test
    void inboxAcceptsValidProductsAndRejectsInvalidOnes() throws Exception {
        String valid = new String(getClass().getClassLoader()
                .getResourceAsStream("samples/aydes/v1/outbound/task.json").readAllBytes(), StandardCharsets.UTF_8);

        mvc.perform(post("/inbox/v1/products").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isAccepted());
        mvc.perform(post("/inbox/v1/products").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"productType\":\"TASK\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void chaosOutageMakesServiceUnavailable() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/sim/v1/chaos/incident")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"outage\":true,\"latencyMs\":0,\"errorRate\":0}"))
                .andExpect(status().isOk());
        try {
            mvc.perform(get("/incident/v1/incidents").header("X-Api-Key", KEY))
                    .andExpect(status().isServiceUnavailable());
        } finally {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/sim/v1/chaos"));
        }
    }

    private String getJson(String path) throws Exception {
        return mvc.perform(get(path).header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
