package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.ImageEntity;
import ch.oliumbi.platform.assets.data.ImageRepository;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetsService {

    private final ImageRepository images;

    public AssetsService(ImageRepository images) {
        this.images = images;
    }

    @Transactional(readOnly = true)
    public Map<UUID, ImageSummary> publicImages(Collection<UUID> ids) {
        var unique = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (unique.isEmpty()) {
            return Map.of();
        }
        return images.findByIdInAndPublicVisibleTrue(unique).stream()
                .collect(Collectors.toMap(ImageEntity::getId, AssetsService::summary));
    }

    @Transactional(readOnly = true)
    public void requireImage(UUID id, String site) {
        images.findByIdAndSite(id, site)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "resource.not_found", "Image not found"));
    }

    public ImageSummary find(Map<UUID, ImageSummary> images, UUID id) {
        return id == null ? null : images.get(id);
    }

    private static ImageSummary summary(ImageEntity image) {
        return new ImageSummary(image.getId().toString(), image.getAlt());
    }
}
