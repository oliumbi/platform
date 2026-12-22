package ch.oliumbi.platform.assets;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ImageVariantRepository extends JpaRepository<ImageVariantEntity, UUID> {

    Optional<ImageVariantEntity> findByImageIdAndSize(UUID imageId, ImageSize size);
}
