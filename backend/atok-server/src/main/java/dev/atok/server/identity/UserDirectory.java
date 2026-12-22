package dev.atok.server.identity;

import dev.atok.server.interop.AydesGateway;
import dev.atok.server.interop.AydesUnavailableException;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Looks people up in the local mirror first and in AYDES second. */
@Service
public class UserDirectory {

    public record Person(String id, String displayName, String callSign, String institutionId, String teamId) {
    }

    private final UserAccountRepository users;
    private final AydesGateway aydes;

    public UserDirectory(UserAccountRepository users, AydesGateway aydes) {
        this.users = users;
        this.aydes = aydes;
    }

    public Optional<Person> find(String id) {
        Optional<Person> local = users.findById(id)
                .map(u -> new Person(u.getId(), u.getDisplayName(), u.getCallSign(), u.getInstitutionId(), u.getTeamId()));
        if (local.isPresent()) {
            return local;
        }
        try {
            return aydes.personnelById(id)
                    .map(p -> new Person(p.personnelId(), p.fullName(), p.callSign(), p.institutionId(), p.teamId()));
        } catch (AydesUnavailableException e) {
            return Optional.empty();
        }
    }
}
