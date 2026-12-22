package dev.atok.contracts.inbound;

import java.util.List;

/** Personnel record as served by the AYDES identity service. Authorization comes only from here. */
public record AydesPersonnel(
        String personnelId,
        String username,
        String fullName,
        String callSign,
        PersonnelCategory category,
        String institutionId,
        String teamId,
        String phone,
        List<String> roles,
        boolean active,
        SourceMeta meta) {
}
