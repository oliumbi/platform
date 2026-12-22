package ch.oliumbi.platform.studio.audit;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * Append-only view of studio.audit_event: only insert and read operations are
 * exposed here, matching the database grants that revoke UPDATE and DELETE.
 */
public interface AuditEventRepository extends Repository<AuditEventEntity, UUID> {

    AuditEventEntity save(AuditEventEntity entity);

    List<AuditEventEntity> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    List<AuditEventEntity> findBySiteOrderByCreatedAtDescIdDesc(String site, Pageable pageable);
}
