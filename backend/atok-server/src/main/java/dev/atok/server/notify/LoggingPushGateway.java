package dev.atok.server.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/** PoC push gateway: records what would be pushed. Replace with FCM/APNs adapters. */
@Component
public class LoggingPushGateway implements PushGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushGateway.class);
    private final AtomicLong sent = new AtomicLong();

    @Override
    public void send(String userId, Map<String, String> data) {
        sent.incrementAndGet();
        log.debug("push -> {} {}", userId, data);
    }

    public long sentCount() {
        return sent.get();
    }
}
