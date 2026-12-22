package dev.atok.contracts.inbound;

import java.util.List;

/** Institution with its communication group and teams. */
public record AydesInstitution(
        String institutionId,
        String name,
        String type,
        String groupCode,
        boolean verified,
        List<AydesTeam> teams,
        SourceMeta meta) {

    public record AydesTeam(String teamId, String name) {
    }
}
