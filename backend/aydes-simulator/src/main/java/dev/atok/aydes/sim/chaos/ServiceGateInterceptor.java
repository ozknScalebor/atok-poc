package dev.atok.aydes.sim.chaos;

import dev.atok.aydes.sim.SimProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Applies to every simulated service path: checks the service is enabled on this instance, checks the
 * shared API key and injects latency, errors or a full outage as configured in {@link ChaosRegistry}.
 */
@Component
public class ServiceGateInterceptor implements HandlerInterceptor {

    public static final String API_KEY_HEADER = "X-Api-Key";

    private final SimProperties props;
    private final ChaosRegistry chaos;

    public ServiceGateInterceptor(SimProperties props, ChaosRegistry chaos) {
        this.props = props;
        this.chaos = chaos;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String service = serviceOf(request.getRequestURI());
        if (!props.enabledServices().contains(service)) {
            response.sendError(HttpStatus.NOT_FOUND.value(), "Service '" + service + "' is not enabled on this instance");
            return false;
        }
        if (props.apiKey() != null && !props.apiKey().isBlank()
                && !props.apiKey().equals(request.getHeader(API_KEY_HEADER))) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "Missing or wrong " + API_KEY_HEADER);
            return false;
        }
        ChaosSettings c = chaos.get(service);
        if (c.latencyMs() > 0) {
            Thread.sleep(c.latencyMs());
        }
        if (c.outage() || (c.errorRate() > 0 && ThreadLocalRandom.current().nextDouble() < c.errorRate())) {
            response.sendError(HttpStatus.SERVICE_UNAVAILABLE.value(), "Simulated failure of AYDES " + service);
            return false;
        }
        return true;
    }

    static String serviceOf(String uri) {
        String[] parts = uri.split("/");
        return parts.length > 1 ? parts[1] : "";
    }
}
