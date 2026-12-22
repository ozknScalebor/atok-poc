package dev.atok.server.identity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {

    Optional<UserAccount> findByUsername(String username);

    @Query("select u from UserAccount u where lower(u.displayName) like lower(concat('%', :q, '%')) "
            + "or lower(u.username) like lower(concat('%', :q, '%')) or lower(u.callSign) like lower(concat('%', :q, '%'))")
    Page<UserAccount> search(String q, Pageable pageable);

    @Query("select u from UserAccount u where u.licenseExpiresAt is not null and u.licenseExpiresAt < :before "
            + "and u.status = dev.atok.server.identity.UserAccount.Status.ACTIVE")
    List<UserAccount> findLicensesExpiringBefore(Instant before);

    List<UserAccount> findByTeamId(String teamId);
}
