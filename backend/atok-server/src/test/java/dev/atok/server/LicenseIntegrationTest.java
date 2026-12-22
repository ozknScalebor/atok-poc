package dev.atok.server;

import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.server.identity.LicenseService;
import dev.atok.server.identity.UserAccount;
import dev.atok.server.identity.UserAccountRepository;
import dev.atok.server.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sweeps change every external account, so this class gets its own application context. */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LicenseIntegrationTest extends IntegrationTest {

    @Autowired
    LicenseService licenses;

    @Autowired
    UserAccountRepository users;

    @Test
    void warnsSevenDaysAndOneDayBeforeExpiryThenDeactivates() throws Exception {
        AydesPersonnel external = aydes.store.personnelPage(0, 300).stream()
                .filter(p -> p.category().isExternal() && p.username().startsWith("user002")).findFirst().orElseThrow();
        String token = token(external.username());
        Instant expires = users.findById(external.personnelId()).orElseThrow().getLicenseExpiresAt();

        licenses.sweep(expires.minus(6, ChronoUnit.DAYS));
        licenses.sweep(expires.minus(12, ChronoUnit.HOURS));
        int deactivated = licenses.sweep(expires.plusSeconds(1));

        UserAccount u = users.findById(external.personnelId()).orElseThrow();
        assertThat(deactivated).isGreaterThanOrEqualTo(1);
        assertThat(u.getStatus()).isEqualTo(UserAccount.Status.LICENSE_EXPIRED);
        assertThat(getJson("/api/notifications", token).findValuesAsString("type"))
                .contains("LICENSE_EXPIRES_7D", "LICENSE_EXPIRES_1D", "LICENSE_EXPIRED");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(external.username(), PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("LICENSE_EXPIRED"));
    }

    @Test
    void aymCanEndALicenseEarlyAndExtendIt() throws Exception {
        String admin = token("aym.admin");
        token("field.intl");

        postJson("/api/admin/users/P900005/license", admin, "{\"action\":\"DEACTIVATE\"}");
        assertThat(users.findById("P900005").orElseThrow().getStatus()).isEqualTo(UserAccount.Status.LICENSE_EXPIRED);

        postJson("/api/admin/users/P900005/license", admin, "{\"action\":\"EXTEND\",\"days\":10}");
        assertThat(users.findById("P900005").orElseThrow().getStatus()).isEqualTo(UserAccount.Status.ACTIVE);
        assertThat(token("field.intl")).isNotBlank();
    }
}
