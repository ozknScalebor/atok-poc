package dev.atok.server.identity;

import dev.atok.server.shared.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AuthController {

    private final AuthService auth;
    private final SettingsService settings;

    public AuthController(AuthService auth, SettingsService settings) {
        this.auth = auth;
        this.settings = settings;
    }

    @PostMapping("/api/auth/login")
    public AuthService.LoginChallenge login(@RequestBody AuthService.LoginRequest request) {
        return auth.login(request);
    }

    public record OtpRequest(String challengeId, String code) {
    }

    @PostMapping("/api/auth/otp")
    public AuthService.LoginResult otp(@RequestBody OtpRequest request) {
        return auth.verifyOtp(request.challengeId(), request.code());
    }

    @GetMapping("/api/me")
    public AuthService.UserView me(CurrentUser user) {
        return auth.me(user.id());
    }

    /** Runtime settings the apps need (e.g. location interval set by AYM). */
    @GetMapping("/api/me/config")
    public Map<String, Object> config(CurrentUser user) {
        SystemSettings s = settings.get();
        return Map.of("locationIntervalSeconds", s.getLocationIntervalSeconds(),
                "onlineThresholdSeconds", s.onlineThresholdSeconds(),
                "sessionTimeoutMinutes", s.getSessionTimeoutMinutes(),
                "operator", user.isOperator());
    }
}
