package dev.atok.server.identity;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Issues ATOK access tokens. Claims carry what modules need without a lookup (name, team, roles...). */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final Clock clock;

    public TokenService(SecretKey jwtKey, Clock clock) {
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
        this.clock = clock;
    }

    public IssuedToken issue(UserAccount u, String deviceId, int ttlMinutes) {
        Instant now = clock.instant();
        Instant exp = now.plus(ttlMinutes, ChronoUnit.MINUTES);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("atok")
                .subject(u.getId())
                .issuedAt(now)
                .expiresAt(exp)
                .claim("name", u.getDisplayName())
                .claim("cs", u.getCallSign())
                .claim("inst", u.getInstitutionId())
                .claim("team", u.getTeamId() == null ? "" : u.getTeamId())
                .claim("cat", u.getCategory())
                .claim("roles", u.getRoles())
                .claim("dev", deviceId == null ? "" : deviceId)
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new IssuedToken(token, exp);
    }

    public record IssuedToken(String accessToken, Instant expiresAt) {
    }
}
