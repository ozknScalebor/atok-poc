package dev.atok.server.interop;

/** AYDES (or one of its services) cannot be reached or its circuit is open. */
public class AydesUnavailableException extends RuntimeException {

    private final String service;

    public AydesUnavailableException(String service, String message) {
        super("AYDES " + service + " unavailable: " + message);
        this.service = service;
    }

    public String service() {
        return service;
    }
}
