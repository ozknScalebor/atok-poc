package dev.atok.server.support;

import dev.atok.aydes.sim.SimProperties;
import dev.atok.aydes.sim.data.SimDataStore;
import dev.atok.contracts.ContractValidator;
import dev.atok.contracts.inbound.AuthenticateResponse;
import dev.atok.contracts.inbound.AydesIncident;
import dev.atok.contracts.inbound.AydesInstitution;
import dev.atok.contracts.inbound.AydesPersonnel;
import dev.atok.contracts.inbound.AydesSymbolSet;
import dev.atok.contracts.inbound.AydesTask;
import dev.atok.server.interop.AydesGateway;
import dev.atok.server.interop.AydesUnavailableException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** In-process AYDES built on the simulator's sample data, with an on/off switch for outage tests. */
public class TestAydesGateway implements AydesGateway {

    public final SimDataStore store = new SimDataStore(new SimProperties(300, 3, 2026, "Atok.2026!", "",
            Set.of("identity", "organization", "incident", "gis", "symbology", "task", "routing", "inbox", "sms"), 0));
    public final List<String> pushed = new CopyOnWriteArrayList<>();
    public final List<String> sms = new CopyOnWriteArrayList<>();
    private final ContractValidator validator = new ContractValidator();
    public volatile boolean available = true;

    private void check(String service) {
        if (!available) {
            throw new AydesUnavailableException(service, "simulated outage");
        }
    }

    @Override
    public AuthenticateResponse authenticate(String username, String password) {
        check("identity");
        return store.personnelByUsername(username).map(p -> !p.active() ? new AuthenticateResponse(false, "INACTIVE", null)
                        : store.defaultPassword().equals(password) ? new AuthenticateResponse(true, null, p)
                        : new AuthenticateResponse(false, "BAD_CREDENTIALS", null))
                .orElse(new AuthenticateResponse(false, "NOT_REGISTERED", null));
    }

    @Override
    public Optional<AydesPersonnel> personnelById(String personnelId) {
        check("identity");
        return store.personnelById(personnelId);
    }

    @Override
    public List<AydesInstitution> institutions() {
        check("organization");
        return new ArrayList<>(store.institutions());
    }

    @Override
    public List<AydesIncident> incidents() {
        check("incident");
        return new ArrayList<>(store.incidents());
    }

    @Override
    public AydesSymbolSet symbolSet() {
        check("symbology");
        return store.symbolSet();
    }

    @Override
    public List<AydesTask> tasks(Instant updatedSince) {
        check("task");
        return store.tasksUpdatedSince(updatedSince);
    }

    @Override
    public Map<String, Object> layer(String layerId) {
        check("gis");
        return store.layers().get(layerId);
    }

    @Override
    public List<Map<String, Object>> geocode(String query) {
        check("gis");
        return store.addresses().stream().filter(a -> ((String) a.get("label")).contains(query)).toList();
    }

    @Override
    public Map<String, Object> route(double fromLon, double fromLat, double toLon, double toLat) {
        check("routing");
        return Map.of("type", "Feature");
    }

    @Override
    public void sendSms(String phone, String text) {
        check("sms");
        sms.add(phone + ":" + text);
    }

    @Override
    public PushResult pushProduct(String envelopeJson) {
        check("inbox");
        List<String> errors = validator.validateOutbound(envelopeJson);
        if (errors.isEmpty()) {
            pushed.add(envelopeJson);
        }
        return new PushResult(errors.isEmpty(), errors);
    }

    @Override
    public Map<String, String> circuitStates() {
        return Map.of("all", available ? "CLOSED" : "OPEN");
    }
}
