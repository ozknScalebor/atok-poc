package dev.atok.server.support;

import dev.atok.server.interop.AydesGateway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full application context against an in-process AYDES; helpers log in and call the API. */
@SpringBootTest(properties = {"atok.media.storage-dir=target/test-media", "atok.aydes.outbound-mode=DRY_RUN",
    "spring.datasource.url=jdbc:h2:mem:${random.uuid};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    public static final String PASSWORD = "Atok.2026!";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper mapper;

    @Autowired
    protected TestAydesGateway aydes;

    @TestConfiguration
    static class AydesStub {

        @Bean
        @Primary
        TestAydesGateway testAydesGateway() {
            return new TestAydesGateway();
        }
    }

    @BeforeEach
    void aydesUp() {
        aydes.available = true;
    }

    protected String token(String username) throws Exception {
        return token(username, "web-" + UUID.randomUUID(), "WEB");
    }

    protected String token(String username, String deviceId, String platform) throws Exception {
        JsonNode otp = loginOtp(username, deviceId, platform);
        JsonNode result = json(mvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeId\":\"%s\",\"code\":\"%s\"}".formatted(otp.get("challengeId").asString(),
                        otp.get("devOtp").asString())))
                .andExpect(status().isOk()));
        return result.get("accessToken").asString();
    }

    protected JsonNode loginOtp(String username, String deviceId, String platform) throws Exception {
        return json(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\",\"deviceId\":\"%s\",\"platform\":\"%s\"}"
                                .formatted(username, PASSWORD, deviceId, platform)))
                .andExpect(status().isOk()));
    }

    protected ResultActions call(AbstractMockHttpServletRequestBuilder<?> request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    protected JsonNode getJson(String path, String token) throws Exception {
        return json(call(get(path), token).andExpect(status().isOk()));
    }

    protected JsonNode postJson(String path, String token, String body) throws Exception {
        return json(call(post(path).contentType(MediaType.APPLICATION_JSON).content(body), token).andExpect(status().isOk()));
    }

    protected JsonNode patchJson(String path, String token, String body) throws Exception {
        return json(call(patch(path).contentType(MediaType.APPLICATION_JSON).content(body), token).andExpect(status().isOk()));
    }

    protected JsonNode json(ResultActions actions) throws Exception {
        String body = actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return body.isEmpty() ? mapper.nullNode() : mapper.readTree(body);
    }

    protected AydesGateway gateway() {
        return aydes;
    }
}
