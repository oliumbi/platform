package ch.oliumbi.platform.assets;

import java.util.List;

public record ImageDetailResponse(ImageResponse image, List<VariantResponse> variants) {
    public static ImageDetailResponse fromImage(ImageEntity image) {
        return new ImageDetailResponse(ImageResponse.fromImage(image),
                image.getVariants().stream().map(VariantResponse::fromVariant).toList());
    }
}
