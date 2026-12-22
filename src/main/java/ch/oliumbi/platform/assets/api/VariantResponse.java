package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.ImageVariantEntity;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "AssetVariantResponse")
public record VariantResponse(String size, String contentType, int width, int height, long bytes, String checksum) {
    public static VariantResponse fromVariant(ImageVariantEntity variant) {
        return new VariantResponse(
                variant.getSize().value(),
                variant.getFormat().contentType(),
                variant.getWidth(),
                variant.getHeight(),
                variant.getByteCount(),
                variant.getChecksum());
    }
}
