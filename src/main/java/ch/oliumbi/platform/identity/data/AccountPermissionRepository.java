package ch.oliumbi.platform.identity.data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountPermissionRepository extends JpaRepository<AccountPermissionEntity, AccountPermissionId> {

    @Query(
            "select p.id.permission from AccountPermissionEntity p where p.id.accountId = :accountId order by p.id.permission")
    List<String> findPermissionNames(@Param("accountId") UUID accountId);

    @Modifying
    @Query(value = """
            INSERT INTO identity.account_permission (account_id, permission, created_at, updated_at)
            VALUES (:accountId, :permission, :now, :now)
            ON CONFLICT (account_id, permission) DO NOTHING
            """, nativeQuery = true)
    int grantIfAbsent(
            @Param("accountId") UUID accountId, @Param("permission") String permission, @Param("now") Instant now);
}
