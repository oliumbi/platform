package ch.oliumbi.platform.assets.data;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ImageRepository extends JpaRepository<ImageEntity, UUID> {

    List<ImageEntity> findByIdInAndPublicVisibleTrue(Collection<UUID> ids);

    Page<ImageEntity> findBySite(String site, Pageable pageable);

    Page<ImageEntity> findBySiteAndPublicVisible(String site, boolean publicVisible, Pageable pageable);

    Page<ImageEntity> findBySiteAndAltContainingIgnoreCase(String site, String alt, Pageable pageable);

    Page<ImageEntity> findBySiteAndPublicVisibleAndAltContainingIgnoreCase(
            String site, boolean publicVisible, String alt, Pageable pageable);

    Optional<ImageEntity> findByIdAndSite(UUID id, String site);

    Optional<ImageEntity> findByIdAndPublicVisibleTrue(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ImageEntity> findLockedByIdAndSite(UUID id, String site);
}
