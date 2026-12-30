package ch.oliumbi.platform.notifications.data;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountNotificationRepository extends JpaRepository<AccountNotificationEntity, AccountNotificationId> {

    @Query("select p from AccountNotificationEntity p where p.id.accountId = :accountId")
    List<AccountNotificationEntity> findByAccountId(@Param("accountId") UUID accountId);

    @Query("select p from AccountNotificationEntity p where p.id.event = :event")
    List<AccountNotificationEntity> findByEvent(@Param("event") String event);

    @Modifying
    @Query(value = """
            INSERT INTO studio.account_notification (account_id, event, in_app, email, created_at, updated_at)
            VALUES (:accountId, :event, :inApp, :email, :now, :now)
            ON CONFLICT (account_id, event) DO UPDATE SET
                in_app = EXCLUDED.in_app,
                email = EXCLUDED.email,
                updated_at = EXCLUDED.updated_at
            """, nativeQuery = true)
    int upsert(
            @Param("accountId") UUID accountId,
            @Param("event") String event,
            @Param("inApp") boolean inApp,
            @Param("email") boolean email,
            @Param("now") OffsetDateTime now);
}
