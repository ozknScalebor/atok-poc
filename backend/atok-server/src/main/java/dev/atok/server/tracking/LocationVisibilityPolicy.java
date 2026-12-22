package dev.atok.server.tracking;

import dev.atok.server.shared.CurrentUser;
import org.springframework.stereotype.Component;

/**
 * Who may see whose position. TİD 4.4.3 refers to a role-based visibility table that is missing from the
 * document; until it is defined: AYM operators see everyone, field personnel see their own team.
 */
@Component
public class LocationVisibilityPolicy {

    public boolean canSee(CurrentUser viewer, PositionRecord target) {
        if (viewer.isOperator() || viewer.id().equals(target.personnelId())) {
            return true;
        }
        return viewer.teamId() != null && !viewer.teamId().isBlank() && viewer.teamId().equals(target.teamId());
    }
}
