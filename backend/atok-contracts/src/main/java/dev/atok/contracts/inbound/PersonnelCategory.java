package dev.atok.contracts.inbound;

/** User categories from the technical requirements. Only AFAD staff have no license expiry. */
public enum PersonnelCategory {
    AFAD_STAFF, NGO, ACCREDITED, VOLUNTEER, FOREIGN;

    public boolean isExternal() {
        return this != AFAD_STAFF;
    }
}
