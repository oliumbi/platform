package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.ImageEntity;
import java.time.Instant;
import java.util.UUID;

public record ImageResponse(UUID id, String site, boolean visible, String alt, Instant createdAt, Instant updatedAt) {
    public static ImageResponse fromImage(ImageEntity image) {
        return new ImageResponse(
                image.getId(),
                image.getSite(),
                image.isPublicVisible(),
                image.getAlt(),
                image.getCreatedAt(),
                image.getUpdatedAt());
    }
}
