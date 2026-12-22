package dev.atok.server.shared;

import java.util.UUID;

public final class Ids {

    private Ids() {
    }

    public static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }
}
