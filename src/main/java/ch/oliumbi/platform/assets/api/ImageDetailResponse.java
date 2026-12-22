package ch.oliumbi.platform.assets.api;

import ch.oliumbi.platform.assets.data.ImageEntity;
import java.util.List;

public record ImageDetailResponse(ImageResponse image, List<VariantResponse> variants) {
    public static ImageDetailResponse fromImage(ImageEntity image) {
        return new ImageDetailResponse(
                ImageResponse.fromImage(image),
                image.getVariants().stream().map(VariantResponse::fromVariant).toList());
    }
}
