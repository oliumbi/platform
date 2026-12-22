package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.assets.api.ImageSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(name = "ZelglihofPublicVariantResponse")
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
