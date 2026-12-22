package ch.oliumbi.platform.notifications.data;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    List<NotificationEntity> findTop100ByAccountIdAndSiteInOrderByCreatedAtDescIdDesc(
            UUID accountId, Collection<String> sites);

    long countByAccountIdAndSiteInAndReadAtIsNull(UUID accountId, Collection<String> sites);

    @Modifying
    @Query("""
            update NotificationEntity n
            set n.readAt = :now
            where n.id = :id
            and n.accountId = :accountId
            and n.site in :sites
            and n.readAt is null
            """)
    int markRead(
            @Param("id") UUID id,
            @Param("accountId") UUID accountId,
            @Param("sites") Collection<String> sites,
            @Param("now") OffsetDateTime now);

    @Modifying
    @Query("""
            update NotificationEntity n
            set n.readAt = :now
            where n.accountId = :accountId
            and n.site in :sites
            and n.readAt is null
            """)
    int markAllRead(
            @Param("accountId") UUID accountId,
            @Param("sites") Collection<String> sites,
            @Param("now") OffsetDateTime now);
}
