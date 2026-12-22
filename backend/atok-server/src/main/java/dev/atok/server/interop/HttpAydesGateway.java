package dev.atok.server.interop;

import dev.atok.contracts.inbound.AuthenticateRequest;
import dev.atok.contracts.inbound.AuthenticateResponse;
import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.contracts.inbound.AydesSymbolSet;
import dev.atok.contracts.inbound.AydesTask;
import dev.atok.contracts.inbound.SmsRequest;
import dev.atok.server.shared.AtokProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;

/** REST implementation with one circuit breaker per AYDES service. */
@Component
public class HttpAydesGateway implements AydesGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };

    private final RestClient identity;
    private final RestClient organization;
    private final RestClient incident;
    private final RestClient gis;
    private final RestClient symbology;
    private final RestClient task;
    private final RestClient routing;
    private final RestClient inbox;
    private final RestClient sms;
    private final CircuitBreakerRegistry breakers;

    public HttpAydesGateway(RestClient.Builder builder, AtokProperties props) {
        AtokProperties.Aydes a = props.aydes();
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(a.timeoutMs()))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofMillis(a.timeoutMs()));
        RestClient.Builder base = builder.clone().requestFactory(factory).defaultHeader("X-Api-Key", a.apiKey());
        this.identity = base.clone().baseUrl(a.identityUrl()).build();
        this.organization = base.clone().baseUrl(a.organizationUrl()).build();
        this.incident = base.clone().baseUrl(a.incidentUrl()).build();
        this.gis = base.clone().baseUrl(a.gisUrl()).build();
        this.symbology = base.clone().baseUrl(a.symbologyUrl()).build();
        this.task = base.clone().baseUrl(a.taskUrl()).build();
        this.routing = base.clone().baseUrl(a.routingUrl()).build();
        this.inbox = base.clone().baseUrl(a.inboxUrl()).build();
        this.sms = base.clone().baseUrl(a.smsUrl()).build();
        this.breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(20)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(15))
                .permittedNumberOfCallsInHalfOpenState(3)
                .ignoreExceptions(HttpClientErrorException.class)
                .build());
        for (String s : List.of("identity", "organization", "incident", "gis", "symbology", "task", "routing", "inbox", "sms")) {
            breakers.circuitBreaker(s);
        }
    }

    @Override
    public AuthenticateResponse authenticate(String username, String password) {
        return call("identity", () -> identity.post().uri("/authenticate").contentType(MediaType.APPLICATION_JSON)
                .body(new AuthenticateRequest(username, password)).retrieve().body(AuthenticateResponse.class));
    }

    @Override
    public Optional<AydesPersonnel> personnelById(String personnelId) {
        return call("identity", () -> {
            try {
                return Optional.ofNullable(identity.get().uri("/personnel/{id}", personnelId).retrieve()
                        .body(AydesPersonnel.class));
            } catch (HttpClientErrorException.NotFound e) {
                return Optional.empty();
            }
        });
    }

    @Override
    public List<AydesInstitution> institutions() {
        return call("organization", () -> organization.get().uri("/institutions").retrieve()
                .body(new ParameterizedTypeReference<List<AydesInstitution>>() {
                }));
    }

    @Override
    public List<AydesIncident> incidents() {
        return call("incident", () -> incident.get().uri("/incidents").retrieve()
                .body(new ParameterizedTypeReference<List<AydesIncident>>() {
                }));
    }

    @Override
    public AydesSymbolSet symbolSet() {
        return call("symbology", () -> symbology.get().uri("/symbol-sets/default").retrieve().body(AydesSymbolSet.class));
    }

    @Override
    public List<AydesTask> tasks(Instant updatedSince) {
        return call("task", () -> task.get()
                .uri(u -> updatedSince == null ? u.path("/tasks").build()
                        : u.path("/tasks").queryParam("updatedSince", updatedSince.toString()).build())
                .retrieve().body(new ParameterizedTypeReference<List<AydesTask>>() {
                }));
    }

    @Override
    public Map<String, Object> layer(String layerId) {
        return call("gis", () -> gis.get().uri("/collections/{id}/items", layerId).retrieve().body(MAP));
    }

    @Override
    public List<Map<String, Object>> geocode(String query) {
        return call("gis", () -> gis.get().uri(u -> u.path("/geocode").queryParam("q", query).build()).retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                }));
    }

    @Override
    public Map<String, Object> route(double fromLon, double fromLat, double toLon, double toLat) {
        return call("routing", () -> routing.get().uri(u -> u.path("/route")
                        .queryParam("fromLon", fromLon).queryParam("fromLat", fromLat)
                        .queryParam("toLon", toLon).queryParam("toLat", toLat).build())
                .retrieve().body(MAP));
    }

    @Override
    public void sendSms(String phone, String text) {
        call("sms", () -> sms.post().uri("/messages").contentType(MediaType.APPLICATION_JSON)
                .body(new SmsRequest(phone, text)).retrieve().toBodilessEntity());
    }

    @Override
    @SuppressWarnings("unchecked")
    public PushResult pushProduct(String envelopeJson) {
        return call("inbox", () -> {
            try {
                inbox.post().uri("/products").contentType(MediaType.APPLICATION_JSON).body(envelopeJson)
                        .retrieve().toBodilessEntity();
                return new PushResult(true, List.of());
            } catch (HttpClientErrorException e) {
                Map<String, Object> body = e.getResponseBodyAs(Map.class);
                Object errors = body == null ? null : body.get("errors");
                return new PushResult(false, errors instanceof List<?> l ? (List<String>) l : List.of(e.getMessage()));
            }
        });
    }

    @Override
    public Map<String, String> circuitStates() {
        Map<String, String> states = new TreeMap<>();
        breakers.getAllCircuitBreakers().forEach(cb -> states.put(cb.getName(), cb.getState().name()));
        return states;
    }

    private <T> T call(String service, Supplier<T> supplier) {
        CircuitBreaker cb = breakers.circuitBreaker(service);
        try {
            return cb.executeSupplier(supplier);
        } catch (CallNotPermittedException e) {
            throw new AydesUnavailableException(service, "circuit open");
        } catch (HttpClientErrorException e) {
            throw e;
        } catch (RestClientException e) {
            throw new AydesUnavailableException(service, e.getMessage());
        }
    }
}
