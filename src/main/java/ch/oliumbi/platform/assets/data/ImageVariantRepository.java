package ch.oliumbi.platform.assets.data;

import ch.oliumbi.platform.assets.image.ImageSize;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageVariantRepository extends JpaRepository<ImageVariantEntity, UUID> {

    Optional<ImageVariantEntity> findByImageIdAndSize(UUID imageId, ImageSize size);
}
