package dev.atok.server.interop;

import dev.atok.contracts.inbound.AuthenticateResponse;
import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.contracts.inbound.AydesSymbolSet;
import dev.atok.contracts.inbound.AydesTask;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The only way ATOK talks to AYDES. Every method may throw {@link AydesUnavailableException}; callers fall
 * back to cached data so that ATOK keeps working while AYDES is down.
 */
public interface AydesGateway {

    AuthenticateResponse authenticate(String username, String password);

    Optional<AydesPersonnel> personnelById(String personnelId);

    List<AydesInstitution> institutions();

    List<AydesIncident> incidents();

    AydesSymbolSet symbolSet();

    List<AydesTask> tasks(Instant updatedSince);

    Map<String, Object> layer(String layerId);

    List<Map<String, Object>> geocode(String query);

    Map<String, Object> route(double fromLon, double fromLat, double toLon, double toLat);

    void sendSms(String phone, String text);

    /** Sends one product envelope to the AYDES inbox. */
    PushResult pushProduct(String envelopeJson);

    /** Circuit state per AYDES service (CLOSED, OPEN, HALF_OPEN). */
    Map<String, String> circuitStates();

    record PushResult(boolean accepted, List<String> errors) {
    }
}
