package dev.atok.server.notify;

import java.util.Map;

/**
 * Mobile push (FCM / APNs, PushKit for calls). The payload never carries content, only a type and an id;
 * the app fetches the content from ATOK over its authenticated channel.
 */
public interface PushGateway {

    void send(String userId, Map<String, String> data);
}
