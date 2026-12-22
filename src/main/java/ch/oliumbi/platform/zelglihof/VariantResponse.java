package ch.oliumbi.platform.zelglihof;

import ch.oliumbi.platform.assets.ImageSummary;

import java.time.Instant;
import java.util.UUID;

public record VariantResponse(
        UUID id,
        UUID productId,
        String name,
        String description,
        String price,
        Integer quantity,
        Instant createdAt,
        Instant updatedAt,
        ImageSummary image,
        VariantStock stock) {
}
