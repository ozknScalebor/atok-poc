package dev.atok.contracts.inbound;

/** One-time-code SMS request to the institutional SMS gateway. */
public record SmsRequest(String phone, String text) {
}
