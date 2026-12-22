package ch.oliumbi.platform.identity.data;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountSessionRepository extends JpaRepository<AccountSessionEntity, UUID> {

    @Modifying
    @Query("""
            update AccountSessionEntity s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.account.id = :accountId
            and s.revokedAt is null
            """)
    int revokeByAccountId(@Param("accountId") UUID accountId, @Param("now") Instant now);

    @Modifying
    @Query("""
            update AccountSessionEntity s
            set s.revokedAt = :now, s.updatedAt = :now
            where s.tokenHash = :tokenHash
            and s.revokedAt is null
            """)
    int revokeByTokenHash(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Query("""
            select s
            from AccountSessionEntity s
            join fetch s.account a
            where s.tokenHash = :tokenHash
            and s.revokedAt is null
            and s.expiresAt > :now
            and a.enabled = true
            """)
    Optional<AccountSessionEntity> findValidSession(@Param("tokenHash") String tokenHash, @Param("now") Instant now);
}
