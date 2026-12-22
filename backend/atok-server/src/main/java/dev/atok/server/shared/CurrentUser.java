package dev.atok.server.shared;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Set;

/** The authenticated user, built from the ATOK access token claims. */
public record CurrentUser(String id, String name, String callSign, String institutionId, String teamId,
                          String category, Set<String> roles, String deviceId) {

    public static CurrentUser of(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new CurrentUser(jwt.getSubject(), jwt.getClaimAsString("name"), jwt.getClaimAsString("cs"),
                jwt.getClaimAsString("inst"), jwt.getClaimAsString("team"), jwt.getClaimAsString("cat"),
                roles == null ? Set.of() : Set.copyOf(roles), jwt.getClaimAsString("dev"));
    }

    public boolean isOperator() {
        return roles.contains(Roles.AYM_OPERATOR) || roles.contains(Roles.AYM_ADMIN);
    }

    public boolean isAdmin() {
        return roles.contains(Roles.AYM_ADMIN);
    }
}
