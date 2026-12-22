package dev.atok.contracts.outbound;

/** PUSH: ATOK sends to AYDES. SERVE: AYDES reads from the ATOK API (high-frequency data is not copied). */
public enum DeliveryMode {
    PUSH, SERVE
}
