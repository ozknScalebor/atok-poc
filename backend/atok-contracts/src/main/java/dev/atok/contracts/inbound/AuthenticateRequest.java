package dev.atok.contracts.inbound;

/** Credential check against the institutional directory (LDAP/AD or SSO in production). */
public record AuthenticateRequest(String username, String password) {
}
