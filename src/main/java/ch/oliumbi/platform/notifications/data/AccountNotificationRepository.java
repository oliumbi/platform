package ch.oliumbi.platform.notifications.data;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountNotificationRepository extends JpaRepository<AccountNotificationEntity, AccountNotificationId> {

    @Query("select p from AccountNotificationEntity p where p.id.accountId = :accountId")
    List<AccountNotificationEntity> findByAccountId(@Param("accountId") UUID accountId);

    @Query("select p from AccountNotificationEntity p where p.id.event = :event")
    List<AccountNotificationEntity> findByEvent(@Param("event") String event);
}
