package dev.atok.server;

import dev.atok.server.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowIntegrationTest extends IntegrationTest {

    @Test
    void logsInWithPasswordAndOneTimeCode() throws Exception {
        String token = token("field.afad");

        JsonNode me = getJson("/api/me", token);

        assertThat(me.get("username").asString()).isEqualTo("field.afad");
        assertThat(me.get("roles").get(0).asString()).isEqualTo("FIELD_PERSONNEL");
        assertThat(aydes.sms).anyMatch(s -> s.startsWith("+90530900003:ATOK code: "));
    }

    @Test
    void deniesUsersWithoutAydesRecord() throws Exception {
        login("nobody", PASSWORD).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("USER_NOT_IN_AYDES"));
    }

    @Test
    void deniesUsersInactiveInAydes() throws Exception {
        login("inactive.user", PASSWORD).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("USER_INACTIVE"));
    }

    @Test
    void rejectsWrongOneTimeCode() throws Exception {
        JsonNode otp = loginOtp("user00005", "web-x", "WEB");

        mvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"%s\",\"code\":\"000000x\"}".formatted(otp.get("challengeId").asString())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));
    }

    @Test
    void locksAccountAfterRepeatedWrongPasswords() throws Exception {
        token("user00010");
        for (int i = 0; i < 5; i++) {
            login("user00010", "wrong").andExpect(status().isUnauthorized());
        }

        login("user00010", PASSWORD).andExpect(status().isLocked()).andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void pairsFirstMobileDeviceAndHoldsAnotherForAymApproval() throws Exception {
        String admin = token("aym.admin");
        token("user00011", "phone-A", "ANDROID");

        JsonNode otp = loginOtp("user00011", "phone-B", "IOS");
        mvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"%s\",\"code\":\"%s\"}".formatted(otp.get("challengeId").asString(),
                                otp.get("devOtp").asString())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_PENDING_APPROVAL"));

        JsonNode pending = getJson("/api/admin/devices?status=PENDING", admin);
        String deviceRowId = null;
        for (JsonNode d : pending) {
            if (d.get("deviceId").asString().equals("phone-B")) {
                deviceRowId = d.get("id").asString();
            }
        }
        assertThat(deviceRowId).isNotNull();
        postJson("/api/admin/devices/" + deviceRowId + "/approve", admin, "");

        assertThat(token("user00011", "phone-B", "IOS")).isNotBlank();
        JsonNode again = loginOtp("user00011", "phone-A", "ANDROID");
        mvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"%s\",\"code\":\"%s\"}".formatted(again.get("challengeId").asString(),
                                again.get("devOtp").asString())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_REVOKED"));
    }

    @Test
    void givesExternalUsersAOneMonthLicenseAndStaffNone() throws Exception {
        JsonNode ngo = getJson("/api/me", token("field.ngo"));
        JsonNode staff = getJson("/api/me", token("field.afad"));

        Instant expires = Instant.parse(ngo.get("licenseExpiresAt").asString());
        assertThat(Duration.between(Instant.now(), expires).toDays()).isBetween(29L, 30L);
        assertThat(staff.get("licenseExpiresAt").isNull()).isTrue();
    }

    @Test
    void keepsFieldUsersOutOfTheAdminApi() throws Exception {
        call(get("/api/admin/settings"), token("field.afad")).andExpect(status().isForbidden());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }
}
