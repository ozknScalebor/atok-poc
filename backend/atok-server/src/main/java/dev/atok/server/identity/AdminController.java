package dev.atok.server.identity;

import dev.atok.server.shared.ApiException;
import dev.atok.server.shared.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.List;
import java.util.Map;

/** AYM administration: users and licenses, device approvals, runtime settings. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserAccountRepository users;
    private final DeviceRepository devices;
    private final LicenseService licenses;
    private final SettingsService settings;
    private final Clock clock;

    public AdminController(UserAccountRepository users, DeviceRepository devices, LicenseService licenses,
                           SettingsService settings, Clock clock) {
        this.users = users;
        this.devices = devices;
        this.licenses = licenses;
        this.settings = settings;
        this.clock = clock;
    }

    @GetMapping("/users")
    public Map<String, Object> users(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "50") int size) {
        Page<UserAccount> p = users.search(q, PageRequest.of(page, Math.min(size, 200), Sort.by("displayName")));
        return Map.of("total", p.getTotalElements(), "items", p.getContent().stream().map(AuthService.UserView::of)
                .map(v -> Map.of("user", v, "status", users.findById(v.id()).map(u -> u.getStatus().name()).orElse("?")))
                .toList());
    }

    public record LicenseAction(String action, Integer days) {
    }

    @PostMapping("/users/{id}/license")
    public AuthService.UserView license(@PathVariable String id, @RequestBody LicenseAction action, CurrentUser admin) {
        UserAccount u = switch (action.action()) {
            case "EXTEND" -> licenses.extend(id, action.days() == null ? settings.get().getExternalLicenseDays() : action.days());
            case "DEACTIVATE" -> licenses.deactivate(id);
            case "ACTIVATE" -> licenses.activate(id);
            default -> throw ApiException.badRequest("UNKNOWN_ACTION", "Use EXTEND, DEACTIVATE or ACTIVATE");
        };
        return AuthService.UserView.of(u);
    }

    @GetMapping("/devices")
    public List<Device> devices(@RequestParam(defaultValue = "PENDING") Device.Status status) {
        return devices.findByStatusOrderByCreatedAtAsc(status);
    }

    /** Approving a device beyond the limit revokes the oldest approved devices (device change). */
    @PostMapping("/devices/{id}/approve")
    @Transactional
    public Device approve(@PathVariable String id, CurrentUser admin) {
        Device d = devices.findById(id).orElseThrow(() -> ApiException.notFound("Device"));
        List<Device> approved = devices.findByUserIdOrderByCreatedAtAsc(d.getUserId()).stream()
                .filter(x -> x.getStatus() == Device.Status.APPROVED).toList();
        int excess = approved.size() + 1 - settings.get().getMaxDevicesPerUser();
        for (int i = 0; i < excess && i < approved.size(); i++) {
            approved.get(i).decide(Device.Status.REVOKED, admin.id(), clock.instant());
        }
        d.decide(Device.Status.APPROVED, admin.id(), clock.instant());
        return d;
    }

    @PostMapping("/devices/{id}/revoke")
    @Transactional
    public Device revoke(@PathVariable String id, CurrentUser admin) {
        Device d = devices.findById(id).orElseThrow(() -> ApiException.notFound("Device"));
        d.decide(Device.Status.REVOKED, admin.id(), clock.instant());
        return d;
    }

    @GetMapping("/settings")
    public SystemSettings settings() {
        return settings.get();
    }

    @PutMapping("/settings")
    public SystemSettings update(@Valid @RequestBody SystemSettings incoming, CurrentUser admin) {
        if (!admin.isAdmin()) {
            throw ApiException.forbidden("ADMIN_ONLY", "Only AYM administrators change settings");
        }
        return settings.update(incoming);
    }
}
