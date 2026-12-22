package dev.atok.server.shared;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;

/**
 * Stateless JWT resource server. In the PoC ATOK issues its own HS256 tokens after AYDES authorization and
 * the second factor; swapping to Keycloak only changes the decoder (issuer + JWKS).
 */
@Configuration
public class SecurityConfig {

    public static final String SERVICE_KEY_HEADER = "X-Api-Key";

    @Bean
    SecretKey jwtKey(AtokProperties props) {
        return new SecretKeySpec(props.security().jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, AtokProperties props) throws Exception {
        DefaultBearerTokenResolver tokenResolver = new DefaultBearerTokenResolver();
        // EventSource cannot set headers, so the SSE stream accepts ?access_token=.
        tokenResolver.setAllowUriQueryParameter(true);

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            Collection<GrantedAuthority> list = roles == null ? List.of()
                    : roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
            return list;
        });

        http.csrf(c -> c.disable())
                .cors(c -> c.configurationSource(cors(props)))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new ServiceKeyFilter(props.security().serviceApiKey()), BearerTokenAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/**", "/actuator/health/**", "/actuator/health", "/actuator/prometheus",
                                "/api/docs/**", "/v3/api-docs/**", "/swagger-ui/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/ogc/**").hasAnyRole(Roles.SERVICE, Roles.AYM_OPERATOR, Roles.AYM_ADMIN)
                        .requestMatchers("/api/admin/**").hasAnyRole(Roles.AYM_ADMIN, Roles.AYM_OPERATOR)
                        .requestMatchers("/api/interop/**").hasAnyRole(Roles.AYM_ADMIN, Roles.AYM_OPERATOR)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(tokenResolver)
                        .jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }

    private static CorsConfigurationSource cors(AtokProperties props) {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOriginPatterns(props.security().corsOrigins());
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("*"));
        c.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", c);
        return source;
    }

    /** Authenticates AYDES (machine client) on /ogc/** with a shared key. Placeholder for OAuth2 + mTLS. */
    static final class ServiceKeyFilter extends OncePerRequestFilter {

        private final String key;

        ServiceKeyFilter(String key) {
            this.key = key;
        }

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            return !request.getRequestURI().startsWith("/ogc/");
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String provided = request.getHeader(SERVICE_KEY_HEADER);
            if (key != null && !key.isBlank() && key.equals(provided)) {
                SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        "aydes", null, List.of(new SimpleGrantedAuthority("ROLE_" + Roles.SERVICE))));
            }
            chain.doFilter(request, response);
        }
    }
}
