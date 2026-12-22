package dev.atok.contracts.inbound;

/** Result of a directory credential check. */
public record AuthenticateResponse(boolean valid, String reason, AydesPersonnel personnel) {
}
