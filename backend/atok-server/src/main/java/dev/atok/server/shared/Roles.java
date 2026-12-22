package dev.atok.server.shared;

/** Roles come from AYDES only (TİD). ATOK maps them to Spring authorities with the ROLE_ prefix. */
public final class Roles {

    public static final String AYM_ADMIN = "AYM_ADMIN";
    public static final String AYM_OPERATOR = "AYM_OPERATOR";
    public static final String FIELD_PERSONNEL = "FIELD_PERSONNEL";
    /** Machine identity of AYDES when it reads served products. */
    public static final String SERVICE = "SERVICE";

    private Roles() {
    }
}
