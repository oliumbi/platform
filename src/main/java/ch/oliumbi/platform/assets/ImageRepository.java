package ch.oliumbi.platform.assets;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ImageRepository extends JpaRepository<ImageEntity, UUID> {

    List<ImageEntity> findByIdInAndPublicVisibleTrue(Collection<UUID> ids);
}
