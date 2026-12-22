package ch.oliumbi.platform.assets.data;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    Page<DocumentEntity> findBySite(String site, Pageable pageable);

    Page<DocumentEntity> findBySiteAndPublicVisible(String site, boolean publicVisible, Pageable pageable);

    Optional<DocumentEntity> findByIdAndSite(UUID id, String site);

    Optional<DocumentEntity> findByIdAndPublicVisibleTrue(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DocumentEntity> findLockedByIdAndSite(UUID id, String site);
}
