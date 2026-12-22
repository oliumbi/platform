package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.ImageEntity;
import java.util.UUID;

/**
 * Public image metadata: only the id and canonical alt text of a visible image.
 * Site servers use it to render meaningful alt attributes without exposing
 * management fields or hidden assets.
 */
public record ImageMetaResponse(UUID id, String alt) {
    public static ImageMetaResponse fromImage(ImageEntity image) {
        return new ImageMetaResponse(image.getId(), image.getAlt());
    }
}
