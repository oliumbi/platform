package ch.oliumbi.platform.identity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AccountPermissionRepository extends JpaRepository<AccountPermissionEntity, AccountPermissionId> {

    @Query("select p.id.permission from AccountPermissionEntity p where p.id.accountId = :accountId order by p.id.permission")
    List<String> findPermissionNames(@Param("accountId") UUID accountId);
}
